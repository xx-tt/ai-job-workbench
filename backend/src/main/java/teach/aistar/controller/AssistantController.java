package teach.aistar.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import teach.aistar.model.Result;
import teach.aistar.service.AssistantService;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 站内 AI 助手：悬浮窗对话（转发扣子智能体），支持非流式与 SSE 流式两种模式
 */
@RestController
@RequestMapping({"/assistant", "/api/assistant"})
public class AssistantController {

    private static final Logger log = LoggerFactory.getLogger(AssistantController.class);
    private static final long SSE_TIMEOUT = 150_000L;

    private final AssistantService assistantService;
    private final ExecutorService streamExecutor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "assistant-sse");
        t.setDaemon(true);
        return t;
    });

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    /** 智能体是否已配置，前端用来决定要不要显示悬浮窗 */
    @GetMapping("status")
    public Result<Map<String, Object>> status() {
        return Result.ok(Map.of("enabled", assistantService.configured(), "streamEnabled", true));
    }

    @PostMapping("chat")
    public Result<Map<String, Object>> chat(@RequestBody ChatRequest request) {
        return Result.ok("ok", assistantService.chat(request.message(), request.conversationId(), request.context()));
    }

    /** SSE 流式对话：逐块推送 delta，结束/异常发送 done / error 事件 */
    @PostMapping(value = "stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT);
        streamExecutor.execute(() -> {
            try {
                emitter.send(SseEmitter.event().name("ready").data(Map.of("ok", true)));
                String conversationId = assistantService.streamChat(
                        request.message(), request.conversationId(), request.context(),
                        delta -> {
                            try {
                                emitter.send(SseEmitter.event().name("delta").data(Map.of("delta", delta)));
                            } catch (IOException e) {
                                throw new IllegalStateException("客户端已断开", e);
                            }
                        });
                emitter.send(SseEmitter.event().name("done").data(Map.of("conversationId", conversationId == null ? "" : conversationId)));
                emitter.complete();
            } catch (Exception e) {
                log.warn("流式助手异常：{}", e.getMessage());
                try {
                    emitter.send(SseEmitter.event().name("error")
                            .data(Map.of("message", e.getMessage() == null ? "流式对话失败" : e.getMessage())));
                } catch (Exception ignored) {
                    // 客户端可能已经断开
                }
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    public record ChatRequest(String message, String conversationId, String context) {
    }
}
