package teach.aistar.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import teach.aistar.mapper.LlmCallLogMapper;
import teach.aistar.model.LlmCallLog;
import teach.aistar.util.SensitiveLogMasker;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * LLM 调用可观测性：统一记录扣子工作流/智能体调用的成本、状态、重试与错误码。
 * <p>
 * 双写策略：先写进程内环形缓冲（最近 100 条），再异步语义上「尽力而为」落库；
 * 审计失败绝不影响主业务，数据库暂不可用时监控页仍能看到最近调用。
 */
@Service
public class LlmCallAuditService {

    private static final Logger log = LoggerFactory.getLogger(LlmCallAuditService.class);
    private static final int BUFFER_LIMIT = 100;

    private final LlmCallLogMapper mapper;
    private final ConcurrentLinkedDeque<LlmCallLog> buffer = new ConcurrentLinkedDeque<>();

    public LlmCallAuditService(LlmCallLogMapper mapper) {
        this.mapper = mapper;
    }

    /** 记录一次调用；异常被吞掉，保证审计不会把业务调用带崩 */
    public void record(String scene, String provider, String workflowId, String status,
                       int retryCount, String errorCode, long costMs,
                       int inputChars, int outputChars, String errorMsg) {
        LlmCallLog entry = new LlmCallLog();
        entry.setScene(scene);
        entry.setProvider(provider == null ? "coze" : provider);
        entry.setWorkflowId(workflowId);
        entry.setStatus(status);
        entry.setRetryCount(retryCount);
        entry.setErrorCode(errorCode);
        entry.setCostMs((int) Math.min(costMs, Integer.MAX_VALUE));
        entry.setInputChars(inputChars);
        entry.setOutputChars(outputChars);
        entry.setErrorMsg(errorMsg == null ? null : truncate(SensitiveLogMasker.mask(errorMsg), 480));

        buffer.addFirst(entry);
        while (buffer.size() > BUFFER_LIMIT) {
            buffer.pollLast();
        }
        try {
            mapper.save(entry);
        } catch (Exception e) {
            log.warn("LLM 调用审计落库失败（已保留在内存缓冲）：{}", e.getMessage());
        }
    }

    /** 监控页总览：总览指标 + 按场景统计 + 错误码分布 + 最近调用 */
    public Map<String, Object> stats() {
        List<LlmCallLog> recent = new ArrayList<>(buffer);
        List<Map<String, Object>> byScene = safe(() -> mapper.statsByScene(), List.of());
        List<Map<String, Object>> errors = safe(() -> mapper.errorDistribution(), List.of());
        Integer dbTotal = safe(() -> mapper.count(), 0);

        // 数据库可用时取库中最近记录，否则回退到内存缓冲
        if (dbTotal != null && dbTotal > 0) {
            List<LlmCallLog> dbRecent = safe(() -> mapper.findRecent(20), List.of());
            if (dbRecent != null && !dbRecent.isEmpty()) {
                recent = dbRecent;
            }
        }

        long total = 0;
        long success = 0;
        long retries = 0;
        long costSum = 0;
        for (Map<String, Object> row : byScene) {
            long c = toLong(row.get("total"));
            total += c;
            success += toLong(row.get("success"));
            retries += toLong(row.get("retries"));
            costSum += c * toLong(row.get("avgCostMs"));
        }
        if (total == 0) {
            for (LlmCallLog item : recent) {
                total++;
                if ("success".equals(item.getStatus())) {
                    success++;
                }
                retries += item.getRetryCount() == null ? 0 : item.getRetryCount();
                costSum += item.getCostMs() == null ? 0 : item.getCostMs();
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", total);
        data.put("success", success);
        data.put("failed", total - success);
        data.put("successRate", total == 0 ? 100 : (int) Math.round(success * 100.0 / total));
        data.put("avgCostMs", total == 0 ? 0 : Math.round(costSum * 1.0 / total));
        data.put("totalRetries", retries);
        data.put("byScene", byScene);
        data.put("errorDistribution", errors);
        data.put("recent", recent);
        data.put("dbAvailable", dbTotal != null);
        return data;
    }

    /** 仅取内存缓冲的最近调用，供单元测试或数据库不可用时验证 */
    public List<LlmCallLog> recentFromBuffer() {
        return List.copyOf(buffer);
    }

    private static <T> T safe(java.util.function.Supplier<T> supplier, T fallback) {
        try {
            T value = supplier.get();
            return value == null ? fallback : value;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static long toLong(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }
}
