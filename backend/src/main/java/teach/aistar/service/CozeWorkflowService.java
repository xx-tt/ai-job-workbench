package teach.aistar.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import teach.aistar.config.CozeProperties;
import teach.aistar.config.PiiProperties;
import teach.aistar.model.WorkflowRunResult;
import teach.aistar.util.CozeApiClient;
import teach.aistar.util.CozeApiClient.CozeApiException;
import teach.aistar.util.PiiMasker;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 扣子工作流调用的统一封装（REST 直连，兼容扣子编程 / TRAE 轻量版新版接口）。
 * <p>
 * 所有 5 条工作流共用：必传 workflow_id + parameters，按配置按需透传
 * app_id / workflow_version / connector_id / is_async；返回统一结构，
 * 并把每次调用的成本/状态/重试写入审计日志。
 */
@Service
public class CozeWorkflowService {

    private static final Logger log = LoggerFactory.getLogger(CozeWorkflowService.class);
    private static final Pattern CODE_PATTERN = Pattern.compile("code\\s*=\\s*(-?\\d+)");

    /** 官方非流式工作流 90s 断开连接，读取超时设 95s 即可 */
    private static final Duration RUN_TIMEOUT = Duration.ofSeconds(95);
    private static final int MAX_RETRY = 2;

    private final CozeApiClient client;
    private final LlmCallAuditService auditService;
    private final CozeProperties properties;

    /** 可选注入：单测直接 new 时保持默认值（安全优先，外发文本默认脱敏） */
    @Autowired(required = false)
    private PiiProperties piiProperties;

    public CozeWorkflowService(CozeApiClient client, LlmCallAuditService auditService, CozeProperties properties) {
        this.client = client;
        this.auditService = auditService;
        this.properties = properties;
    }

    /**
     * 同步执行工作流
     *
     * @param workflowId 工作流 ID（空则抛错，避免误打到别人的工作流）
     * @param parameters 开始节点入参，key 必须与开始节点变量名完全一致
     */
    public WorkflowRunResult run(String workflowId, Map<String, Object> parameters) {
        if (workflowId == null || workflowId.isBlank() || workflowId.startsWith("TODO")) {
            throw new IllegalStateException("工作流 ID 未配置，请先在 application.yml 中回填真实的 workflow_id");
        }

        Map<String, Object> params = parameters == null ? Map.of() : parameters;
        boolean maskPii = piiProperties == null || piiProperties.isMaskOutboundText();
        JSONObject body = buildRunBody(workflowId, params, properties, maskPii);
        int inputChars = safeJsonLength(params);
        log.info("调用工作流 id={} 参数keys={} appId={} 入参PII脱敏={}", workflowId, params.keySet(),
                properties == null ? "" : properties.getAppId(), maskPii);

        long start = System.currentTimeMillis();
        int[] retries = new int[1];
        try {
            JSONObject resp = createWithRetry(body, retries);
            long cost = System.currentTimeMillis() - start;
            String rawData = resp.getString("data");
            Object parsed = parseData(rawData);
            int code = resp.getIntValue("code");

            log.info("工作流执行完成 code={} msg={} 耗时={}ms debugUrl={}",
                    code, resp.getString("msg"), cost, resp.getString("debug_url"));

            audit(sceneOf(workflowId), workflowId, code == 0 ? "success" : "failed",
                    retries[0], String.valueOf(code), cost, inputChars,
                    rawData == null ? 0 : rawData.length(), resp.getString("msg"));

            return new WorkflowRunResult(
                    code,
                    resp.getString("msg"),
                    resp.getString("execute_id"),
                    parsed,
                    rawData,
                    cost,
                    resp.getString("debug_url")
            );
        } catch (RuntimeException e) {
            long cost = System.currentTimeMillis() - start;
            audit(sceneOf(workflowId), workflowId, "failed", retries[0], String.valueOf(extractCode(e)),
                    cost, inputChars, 0, e.getMessage());
            throw e;
        }
    }

    /**
     * 构造 /v1/workflow/run 请求体：旧配置只传 workflow_id + parameters，
     * 新版应用内工作流填入 app_id 后自动带上，资源库工作流可指定 workflow_version。
     */
    public static JSONObject buildRunBody(String workflowId, Map<String, Object> params, CozeProperties p) {
        return buildRunBody(workflowId, params, p, false);
    }

    /**
     * 完整版构造：maskPii=true 时，在「唯一的对外出口」把入参文本里的手机号/邮箱/身份证掩码。
     * 岗位匹配、模拟面试、岗位推荐都传 resume_text，联系方式对模型判断并无帮助，脱敏不影响匹配质量，
     * 但能避免 PII 随 Prompt 发到第三方平台并落进调用审计。
     */
    public static JSONObject buildRunBody(String workflowId, Map<String, Object> params,
                                          CozeProperties p, boolean maskPii) {
        JSONObject body = new JSONObject();
        body.put("workflow_id", workflowId);
        Map<String, Object> outbound = maskPii ? maskParams(params) : params;
        body.put("parameters", outbound == null ? new JSONObject() : new JSONObject(outbound));
        if (p != null) {
            putIfPresent(body, "app_id", p.getAppId());
            putIfPresent(body, "workflow_version", p.getWorkflowVersion());
            putIfPresent(body, "connector_id", p.getConnectorId());
            if (p.isAsyncMode()) {
                body.put("is_async", true);
            }
        }
        return body;
    }

    /** 递归处理开始节点入参：String / List / Map 里的文本都过一遍掩码 */
    private static Map<String, Object> maskParams(Map<String, Object> params) {
        if (params == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        params.forEach((key, value) -> out.put(key, maskValue(value)));
        return out;
    }

    private static Object maskValue(Object value) {
        if (value instanceof String s) {
            return PiiMasker.text(s);
        }
        if (value instanceof List<?> list) {
            List<Object> out = new ArrayList<>(list.size());
            list.forEach(item -> out.add(maskValue(item)));
            return out;
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> out = new LinkedHashMap<>();
            map.forEach((key, item) -> out.put(String.valueOf(key), maskValue(item)));
            return out;
        }
        return value;
    }

    private static void putIfPresent(JSONObject body, String key, String value) {
        if (value == null) {
            return;
        }
        String v = value.trim();
        if (!v.isEmpty() && !v.startsWith("${")) {
            body.put(key, v);
        }
    }

    /** 把 workflowId 反查成 W1~W5 场景名，便于监控页按场景聚合 */
    private String sceneOf(String workflowId) {
        if (properties == null) {
            return "WORKFLOW";
        }
        if (workflowId.equals(properties.getWorkFlowResumeId())) return "W1";
        if (workflowId.equals(properties.getWorkFlowMatchId())) return "W2";
        if (workflowId.equals(properties.getWorkFlowInterviewId())) return "W3";
        if (workflowId.equals(properties.getWorkFlowReportId())) return "W4";
        if (workflowId.equals(properties.getWorkFlowCareerId())) return "W5";
        return "WORKFLOW";
    }

    /**
     * 仅对临时性错误退避重试（插件限流 4024、服务端异常 5000、频率限制 4404、网络异常）。
     * 鉴权失效（4100/4101）、未发布（4200）、参数错误（4000）直接抛，附带修复建议。
     */
    private JSONObject createWithRetry(JSONObject body, int[] retries) {
        RuntimeException last = null;
        for (int attempt = 0; attempt <= MAX_RETRY; attempt++) {
            retries[0] = attempt;
            try {
                return client.post("/v1/workflow/run", body.toJSONString(), RUN_TIMEOUT);
            } catch (RuntimeException e) {
                last = e;
                int code = extractCode(e);
                boolean retryable;
                if (e instanceof CozeApiException && ((CozeApiException) e).getCode() != -1) {
                    retryable = CozeApiClient.isRetryable(code);
                } else {
                    retryable = true;
                }
                if (!retryable || attempt == MAX_RETRY) {
                    throw e;
                }
                long wait = 3000L * (attempt + 1);
                log.warn("工作流调用失败（第 {}/{} 次），{}ms 后重试：{}", attempt + 1, MAX_RETRY, wait, e.getMessage());
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
        throw last;
    }

    private int extractCode(RuntimeException e) {
        if (e instanceof CozeApiException) {
            return ((CozeApiException) e).getCode();
        }
        String message = e.getMessage();
        if (message == null) {
            return -1;
        }
        Matcher matcher = CODE_PATTERN.matcher(message);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }
        if (message.contains("4024") || message.contains("rate-limited")) {
            return 4024;
        }
        if (message.contains("5000")) {
            return 5000;
        }
        return -1;
    }

    private int safeJsonLength(Object value) {
        try {
            String text = JSON.toJSONString(value);
            return text == null ? 0 : text.length();
        } catch (Exception e) {
            return 0;
        }
    }

    private void audit(String scene, String workflowId, String status, int retryCount,
                       String errorCode, long costMs, int inputChars, int outputChars, String errorMsg) {
        if (auditService == null) {
            return;
        }
        try {
            auditService.record(scene, "coze", workflowId, status, retryCount, errorCode,
                    costMs, inputChars, outputChars, errorMsg);
        } catch (Exception e) {
            log.warn("审计记录失败（忽略）：{}", e.getMessage());
        }
    }

    /** 结束节点的 data 是被转义的 JSON 字符串，这里解析成对象；解析失败原样返回 */
    private Object parseData(String data) {
        if (data == null || data.isBlank()) {
            return null;
        }
        try {
            return JSON.parse(data);
        } catch (Exception e) {
            log.warn("工作流返回数据不是合法 JSON，原样返回：{}", data);
            return data;
        }
    }
}
