package teach.aistar.util;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

/**
 * 扣子 OpenAPI REST 直连客户端。
 * <p>
 * 不绑定特定版本的 Java SDK：平台改版后新增的 {@code app_id} / {@code workflow_version} /
 * {@code connector_id} / {@code is_async} 可由业务层按需透传；同时把 4100/4101/4200/4000
 * 等错误码翻译成可执行的修复建议，避免前端只看到一句「系统异常」。
 */
public class CozeApiClient {

    private final String baseUrl;
    private final String token;
    private final HttpClient httpClient;

    public CozeApiClient(String baseUrl, String token) {
        this(baseUrl, token, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
    }

    public CozeApiClient(String baseUrl, String token, HttpClient httpClient) {
        this.baseUrl = baseUrl == null ? "https://api.coze.cn" : baseUrl.replaceAll("/+$", "");
        this.token = token;
        this.httpClient = httpClient;
    }

    public JSONObject post(String path, String jsonBody, Duration timeout) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(uri(path))
                .timeout(timeout)
                .header("Authorization", "Bearer " + (token == null ? "" : token))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();
        return send(request);
    }

    public JSONObject get(String path, Duration timeout) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(uri(path))
                .timeout(timeout)
                .header("Authorization", "Bearer " + (token == null ? "" : token))
                .GET()
                .build();
        return send(request);
    }

    /**
     * 上传文件到扣子文件服务（POST /v1/files/upload），返回 file_id。
     * <p>
     * 工作流开始节点的 File 类型参数可直接传 {@code {"file_id":"..."}}，不依赖公网可访问 URL，
     * 因此七牛测试域名失效时依然能走通简历解析。需要 PAT 勾选 uploadFile 权限。
     */
    public String uploadFile(byte[] bytes, String fileName) {
        return uploadFile(bytes, fileName, Duration.ofSeconds(60));
    }

    public String uploadFile(byte[] bytes, String fileName, Duration timeout) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("文件内容为空，无法上传到扣子");
        }
        String boundary = "----CozeWorkbench" + UUID.randomUUID().toString().replace("-", "");
        byte[] body = buildMultipartBody(boundary, safeFileName(fileName), bytes);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(uri("/v1/files/upload"))
                .timeout(timeout == null ? Duration.ofSeconds(60) : timeout)
                .header("Authorization", "Bearer " + (token == null ? "" : token))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        JSONObject json = send(request);
        JSONObject data = json.getJSONObject("data");
        String id = data == null ? null : data.getString("id");
        if (id == null || id.isBlank()) {
            throw new CozeApiException(-1, "扣子文件上传未返回 file_id", null,
                    "确认 PAT 勾选了 uploadFile 权限，且文件为支持的 PDF 格式");
        }
        return id;
    }

    /** 构造 multipart/form-data 请求体：字段名固定为 file，Content-Type 按 PDF 上传 */
    static byte[] buildMultipartBody(String boundary, String fileName, byte[] bytes) {
        byte[] head = ("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n"
                + "Content-Type: application/pdf\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] body = new byte[head.length + bytes.length + tail.length];
        System.arraycopy(head, 0, body, 0, head.length);
        System.arraycopy(bytes, 0, body, head.length, bytes.length);
        System.arraycopy(tail, 0, body, head.length + bytes.length, tail.length);
        return body;
    }

    /** 仅接受 ASCII 安全的 .pdf 文件名，中文或特殊字符统一降级为 resume.pdf，避免 multipart 头编码问题 */
    static String safeFileName(String fileName) {
        if (fileName == null) {
            return "resume.pdf";
        }
        String name = fileName.trim();
        boolean asciiSafe = name.chars().allMatch(c -> c > 31 && c < 127 && c != '"' && c != '\\');
        if (!asciiSafe || !name.toLowerCase().endsWith(".pdf")) {
            return "resume.pdf";
        }
        return name;
    }

    private URI uri(String path) {
        return URI.create(baseUrl + (path.startsWith("/") ? path : "/" + path));
    }

    private JSONObject send(HttpRequest request) {
        try {
            HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            String body = resp.body();
            JSONObject json;
            try {
                json = JSON.parseObject(body);
            } catch (Exception e) {
                throw new CozeApiException(-1, "扣子返回内容无法解析（HTTP " + resp.statusCode() + "）",
                        null, "检查 base-url 是否正确，或稍后重试");
            }
            if (json == null) {
                throw new CozeApiException(-1, "扣子返回空响应（HTTP " + resp.statusCode() + "）",
                        null, "检查网络与扣子服务状态");
            }
            int code = json.getIntValue("code");
            if (code != 0) {
                String msg = json.getString("msg");
                JSONObject detail = json.getJSONObject("detail");
                String logid = detail == null ? null : detail.getString("logid");
                throw new CozeApiException(code, msg, logid, explain(code, msg));
            }
            return json;
        } catch (CozeApiException e) {
            throw e;
        } catch (Exception e) {
            throw new CozeApiException(-1, "调用扣子接口失败：" + e.getMessage(),
                    null, "检查网络、base-url 与超时设置");
        }
    }

    /**
     * 把平台错误码翻译成可操作的修复建议。
     * 4101 同时覆盖「令牌错误」和「权限不足」，因此结合 msg 文本进一步区分。
     */
    public static String explain(int code, String msg) {
        String text = msg == null ? "" : msg.toLowerCase();
        boolean tokenInvalidText = text.contains("token you entered is incorrect")
                || text.contains("authentication is invalid")
                || text.contains("invalid token")
                || text.contains("access token");
        switch (code) {
            case 4100:
            case 4101:
                if (tokenInvalidText && code == 4101) {
                    return "PAT 已失效或被重置：请到扣子控制台重新生成个人访问令牌，勾选 Workflow.run 等权限并绑定工作流所在空间，回填 coze.api.token";
                }
                return "鉴权失败（PAT 无效、已过期，或未开通对应权限/空间）：请重新生成 PAT，勾选 run 权限并选择工作流所在工作空间，回填 coze.api.token";
            case 4200:
                return "工作流未发布或不存在：请确认工作流已发布为 API 服务，并核对 application.yml 中的 workflow_id";
            case 4000:
                return "请求参数错误：核对 workflow_id（19 位）、开始节点参数名，且 app_id 与 bot_id 不要同时传入";
            case 4404:
                return "扣子接口触发频率限制（QPS）：稍后重试或降低调用频率";
            case 4024:
                return "扣子插件限流：系统会自动退避重试，仍失败请稍后再试";
            case 5000:
                return "扣子服务端临时异常：系统会自动退避重试，仍失败请稍后再试";
            case 6003:
                return "异步运行是付费版能力：请关闭 coze.api.async-mode，或升级扣子套餐";
            default:
                if (tokenInvalidText) {
                    return "PAT 鉴权失败：请重新生成 PAT 并回填 coze.api.token";
                }
                if (text.contains("timeout")) {
                    return "扣子响应超时：检查工作流耗时，或改用流式/异步运行";
                }
                return "请结合 msg 与 detail.logid 在扣子控制台排查";
        }
    }

    /** 鉴权类错误：重试没有意义，必须换 token */
    public static boolean isAuthError(int code) {
        return code == 4100 || code == 4101;
    }

    /** 临时性错误：适合退避重试 */
    public static boolean isRetryable(int code) {
        return code == 4024 || code == 5000 || code == 4404 || code == -1;
    }

    /** 带错误码、日志 id 和修复提示的扣子异常；继承 IllegalStateException 以便全局处理器原样展示给前端 */
    public static class CozeApiException extends IllegalStateException {

        private final int code;
        private final String msg;
        private final String logid;
        private final String hint;

        public CozeApiException(int code, String msg, String logid, String hint) {
            super(buildMessage(code, msg, logid, hint));
            this.code = code;
            this.msg = msg;
            this.logid = logid;
            this.hint = hint;
        }

        private static String buildMessage(int code, String msg, String logid, String hint) {
            StringBuilder sb = new StringBuilder();
            sb.append("扣子接口返回错误 code=").append(code);
            if (msg != null && !msg.isBlank()) {
                sb.append("：").append(msg);
            }
            if (logid != null && !logid.isBlank()) {
                sb.append("（logid=").append(logid).append("）");
            }
            if (hint != null && !hint.isBlank()) {
                sb.append("｜处理建议：").append(hint);
            }
            return sb.toString();
        }

        public int getCode() {
            return code;
        }

        public String getMsg() {
            return msg;
        }

        public String getLogid() {
            return logid;
        }

        public String getHint() {
            return hint;
        }
    }
}
