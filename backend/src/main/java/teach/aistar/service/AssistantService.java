package teach.aistar.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import teach.aistar.config.CozeProperties;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * 站内 AI 助手：把用户问题转发给扣子「智能体」，并维持多轮会话。
 * <p>
 * 扣子智能体的对话接口与工作流不是一套，调用是三步：
 * 1) POST /v3/chat            提交一条用户消息，拿到 chat_id + conversation_id（异步）
 * 2) GET  /v3/chat/retrieve   轮询状态，直到 completed
 * 3) GET  /v3/chat/message/list 拉取该轮回复
 */
@Service
public class AssistantService {

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

    private final CozeProperties properties;
    private final LlmCallAuditService auditService;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public AssistantService(CozeProperties properties, LlmCallAuditService auditService) {
        this.properties = properties;
        this.auditService = auditService;
    }

    /** 是否已配置智能体 id */
    public boolean configured() {
        String botId = properties.getBotId();
        return botId != null && !botId.isBlank() && !botId.startsWith("TODO");
    }

    /**
     * 发一条消息给智能体。
     *
     * @param message        用户输入
     * @param conversationId 上一轮的会话 id，首次传 null 即新建会话
     * @param context        前端附带的页面上下文，会拼在问题前面辅助回答
     */
    public Map<String, Object> chat(String message, String conversationId, String context) {
        if (!configured()) {
            throw new IllegalStateException("智能体 ID 未配置，请在 application.yml 填写 coze.api.bot-id");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("请输入要问的内容");
        }

        String question = buildQuestion(message.trim(), context);
        long begin = System.currentTimeMillis();
        try {
            Map<String, Object> start = startChat(question, conversationId);
            String chatId = str(start.get("id"));
            String convId = str(start.get("conversation_id"));
            if (chatId == null || chatId.isBlank()) {
                throw new IllegalStateException("智能体没有返回 chat_id：" + start);
            }

            String status = waitForCompletion(chatId, convId);
            if (!"completed".equals(status)) {
                throw new IllegalStateException("智能体对话未正常结束，状态=" + status);
            }

            String reply = fetchReply(chatId, convId);
            long cost = System.currentTimeMillis() - begin;
            log.info("助手对话完成 conversationId={} chatId={} 耗时={}ms", convId, chatId, cost);
            audit("assistant", question.length(), reply.length(), cost, "success", null);

            Map<String, Object> data = new HashMap<>();
            data.put("reply", reply);
            data.put("conversationId", convId);
            data.put("chatId", chatId);
            data.put("cost", cost);
            return data;
        } catch (RuntimeException e) {
            audit("assistant", question.length(), 0, System.currentTimeMillis() - begin, "failed", e.getMessage());
            throw e;
        }
    }

    /**
     * SSE 流式对话：逐块把扣子智能体的增量回复推给回调，降低首字延迟。
     *
     * @return conversationId（供下一轮续接多轮会话）
     */
    public String streamChat(String message, String conversationId, String context, Consumer<String> onDelta) {
        if (!configured()) {
            throw new IllegalStateException("智能体 ID 未配置，请在 application.yml 填写 coze.api.bot-id");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("请输入要问的内容");
        }

        String question = buildQuestion(message.trim(), context);
        long begin = System.currentTimeMillis();
        AtomicReference<String> convId = new AtomicReference<>(conversationId);
        AtomicInteger outputChars = new AtomicInteger();

        JSONObject body = new JSONObject();
        body.put("bot_id", properties.getBotId());
        body.put("user_id", properties.getUserId());
        body.put("stream", true);
        body.put("auto_save_history", true);
        if (conversationId != null && !conversationId.isBlank()) {
            body.put("conversation_id", conversationId);
        }
        JSONObject msg = new JSONObject();
        msg.put("role", "user");
        msg.put("content", question);
        msg.put("content_type", "text");
        JSONArray messages = new JSONArray();
        messages.add(msg);
        body.put("additional_messages", messages);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(properties.getBaseUrl() + "/v3/chat"))
                .timeout(Duration.ofSeconds(120))
                .header("Authorization", "Bearer " + properties.getToken())
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(body.toJSONString()))
                .build();

        try {
            HttpResponse<Stream<String>> response = httpClient.send(request, HttpResponse.BodyHandlers.ofLines());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("扣子流式对话返回 HTTP " + response.statusCode());
            }
            try (Stream<String> lines = response.body()) {
                lines.forEach(line -> {
                    if (!line.startsWith("data:")) {
                        return;
                    }
                    String payload = line.substring(5).trim();
                    if (payload.isEmpty() || "[DONE]".equals(payload)) {
                        return;
                    }
                    try {
                        JSONObject event = JSON.parseObject(payload);
                        String cid = event.getString("conversation_id");
                        if (cid != null && !cid.isBlank()) {
                            convId.set(cid);
                        }
                        if ("assistant".equals(event.getString("role")) && "answer".equals(event.getString("type"))) {
                            String delta = event.getString("content");
                            if (delta != null && !delta.isEmpty()) {
                                outputChars.addAndGet(delta.length());
                                onDelta.accept(delta);
                            }
                        }
                    } catch (Exception ignored) {
                        // 忽略单条无法解析的心跳/控制事件
                    }
                });
            }
            if (outputChars.get() == 0) {
                throw new IllegalStateException("智能体没有返回流式回答，请检查机器人配置");
            }
            long cost = System.currentTimeMillis() - begin;
            log.info("助手流式对话完成 conversationId={} chars={} 耗时={}ms",
                    convId.get(), outputChars.get(), cost);
            audit("assistant_stream", question.length(), outputChars.get(), cost, "success", null);
            return convId.get();
        } catch (RuntimeException e) {
            audit("assistant_stream", question.length(), outputChars.get(),
                    System.currentTimeMillis() - begin, "failed", e.getMessage());
            throw e;
        } catch (Exception e) {
            audit("assistant_stream", question.length(), outputChars.get(),
                    System.currentTimeMillis() - begin, "failed", e.getMessage());
            throw new IllegalStateException("调用扣子流式对话接口失败：" + e.getMessage(), e);
        }
    }

    private void audit(String scene, int inputChars, int outputChars, long costMs,
                       String status, String errorMsg) {
        if (auditService == null) {
            return;
        }
        try {
            auditService.record(scene, "coze", properties.getBotId(), status, 0, null,
                    costMs, inputChars, outputChars, errorMsg);
        } catch (Exception e) {
            log.warn("助手调用审计失败（忽略）：{}", e.getMessage());
        }
    }

    /** 把页面上下文拼进问题，让助手知道用户当前在看哪一页 */
    private String buildQuestion(String message, String context) {
        if (context == null || context.isBlank()) {
            return message;
        }
        return "【用户当前所在页面】" + context.trim() + "\n【用户问题】" + message;
    }

    private Map<String, Object> startChat(String question, String conversationId) {
        JSONObject body = new JSONObject();
        body.put("bot_id", properties.getBotId());
        body.put("user_id", properties.getUserId());
        body.put("stream", false);
        body.put("auto_save_history", true);
        if (conversationId != null && !conversationId.isBlank()) {
            body.put("conversation_id", conversationId);
        }

        JSONObject msg = new JSONObject();
        msg.put("role", "user");
        msg.put("content", question);
        msg.put("content_type", "text");
        JSONArray messages = new JSONArray();
        messages.add(msg);
        body.put("additional_messages", messages);

        JSONObject resp = post("/v3/chat", body.toJSONString());
        JSONObject data = resp.getJSONObject("data");
        if (data == null) {
            throw new IllegalStateException("智能体调用失败：" + resp.getString("msg"));
        }
        return data;
    }

    /** 轮询直到 completed；失败/需人工处理会提前返回 */
    private String waitForCompletion(String chatId, String convId) {
        String status = "in_progress";
        for (int i = 0; i < properties.getBotPollMaxTimes(); i++) {
            try {
                Thread.sleep(properties.getBotPollInterval());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("对话被中断");
            }
            JSONObject resp = get("/v3/chat/retrieve?conversation_id=" + convId + "&chat_id=" + chatId);
            JSONObject data = resp.getJSONObject("data");
            if (data == null) {
                throw new IllegalStateException("查询对话状态失败：" + resp.getString("msg"));
            }
            status = data.getString("status");
            if ("completed".equals(status) || "failed".equals(status)
                    || "canceled".equals(status) || "requires_action".equals(status)) {
                return status;
            }
        }
        return status;
    }

    /** 拉取这一轮里 assistant 的文本回答 */
    private String fetchReply(String chatId, String convId) {
        JSONObject resp = get("/v3/chat/message/list?conversation_id=" + convId + "&chat_id=" + chatId);
        JSONArray data = resp.getJSONArray("data");
        if (data == null || data.isEmpty()) {
            throw new IllegalStateException("智能体没有返回消息内容");
        }
        for (int i = data.size() - 1; i >= 0; i--) {
            JSONObject item = data.getJSONObject(i);
            if (!"assistant".equals(item.getString("role"))) {
                continue;
            }
            if (!"answer".equals(item.getString("type"))) {
                continue;
            }
            String content = item.getString("content");
            if (content != null && !content.isBlank()) {
                return content.trim();
            }
        }
        throw new IllegalStateException("智能体没有给出文本回答，请检查智能体是否有正常回复");
    }

    private JSONObject post(String path, String jsonBody) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(properties.getBaseUrl() + path))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + properties.getToken())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        return send(request);
    }

    private JSONObject get(String path) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(properties.getBaseUrl() + path))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + properties.getToken())
                .GET()
                .build();
        return send(request);
    }

    private JSONObject send(HttpRequest request) {
        try {
            HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject json = JSON.parseObject(resp.body());
            if (json == null) {
                throw new IllegalStateException("扣子返回内容无法解析：" + resp.body());
            }
            int code = json.getIntValue("code");
            if (code != 0) {
                throw new IllegalStateException("扣子接口返回错误 code=" + code + "：" + json.getString("msg"));
            }
            return json;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("调用扣子对话接口失败：" + e.getMessage(), e);
        }
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
