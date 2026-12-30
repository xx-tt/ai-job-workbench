package teach.aistar.service;

import com.alibaba.fastjson2.JSON;
import com.coze.openapi.client.workflows.run.RunWorkflowReq;
import com.coze.openapi.client.workflows.run.RunWorkflowResp;
import com.coze.openapi.service.service.CozeAPI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import teach.aistar.config.CozeProperties;
import teach.aistar.model.WorkflowRunResult;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 扣子工作流调用的统一封装
 * <p>
 * 所有 5 条工作流共用：只传 workflowId 和 parameters（parameters 的 key 必须等于工作流
 * 「开始节点」的参数名），返回统一结构，并把每次调用的成本/状态/重试写入审计日志。
 */
@Service
public class CozeWorkflowService {

    private static final Logger log = LoggerFactory.getLogger(CozeWorkflowService.class);
    private static final Pattern CODE_PATTERN = Pattern.compile("code\\s*=\\s*(\\d+)");

    private final CozeAPI cozeAPI;
    private final LlmCallAuditService auditService;
    private final CozeProperties properties;

    /** 可重试的错误：插件限流（4024）和扣子内部临时错误（5000） */
    private static final int MAX_RETRY = 2;

    public CozeWorkflowService(CozeAPI cozeAPI, LlmCallAuditService auditService, CozeProperties properties) {
        this.cozeAPI = cozeAPI;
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
        int inputChars = safeJsonLength(params);
        log.info("调用工作流 id={} 参数keys={}", workflowId, params.keySet());

        long start = System.currentTimeMillis();
        int[] retries = new int[1];
        try {
            RunWorkflowResp resp = createWithRetry(workflowId, params, retries);
            long cost = System.currentTimeMillis() - start;

            String rawData = resp.getData();
            Object parsed = parseData(rawData);

            log.info("工作流执行完成 code={} msg={} 耗时={}ms debugUrl={}",
                    resp.getCode(), resp.getMsg(), cost, resp.getDebugURL());

            audit(sceneOf(workflowId), workflowId, resp.getCode() == null || resp.getCode() == 0 ? "success" : "failed",
                    retries[0], resp.getCode() == null ? null : String.valueOf(resp.getCode()),
                    cost, inputChars, rawData == null ? 0 : rawData.length(), resp.getMsg());

            return new WorkflowRunResult(
                    resp.getCode(),
                    resp.getMsg(),
                    resp.getExecuteID(),
                    parsed,
                    rawData,
                    cost,
                    resp.getDebugURL()
            );
        } catch (RuntimeException e) {
            long cost = System.currentTimeMillis() - start;
            audit(sceneOf(workflowId), workflowId, "failed", retries[0], extractCode(e.getMessage()),
                    cost, inputChars, 0, e.getMessage());
            throw e;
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
     * 扣子搜索插件会限流（4024）、服务端也会偶发内部错误（5000），
     * 这两类都是暂时的，退避重试即可；其它错误（参数错、工作流不存在）直接抛。
     */
    private RunWorkflowResp createWithRetry(String workflowId, Map<String, Object> params, int[] retries) {
        RuntimeException last = null;
        for (int attempt = 0; attempt <= MAX_RETRY; attempt++) {
            retries[0] = attempt;
            try {
                return cozeAPI.workflows().runs().create(
                        RunWorkflowReq.builder()
                                .workflowID(workflowId)
                                .parameters(params)
                                .build()
                );
            } catch (RuntimeException e) {
                last = e;
                if (!retryable(e) || attempt == MAX_RETRY) {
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

    private boolean retryable(RuntimeException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        return msg.contains("code=4024") || msg.contains("code=5000")
                || msg.contains("rate-limited") || msg.contains("unexpected internal error");
    }

    private String extractCode(String message) {
        if (message == null) {
            return null;
        }
        Matcher matcher = CODE_PATTERN.matcher(message);
        if (matcher.find()) {
            return matcher.group(1);
        }
        if (message.contains("4024") || message.contains("rate-limited")) {
            return "4024";
        }
        if (message.contains("5000")) {
            return "5000";
        }
        return "EXCEPTION";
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

    /**
     * 结束节点的 data 是被转义的 JSON 字符串，这里解析成对象；解析失败原样返回
     */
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
