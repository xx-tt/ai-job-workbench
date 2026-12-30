package teach.aistar.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.Result;
import teach.aistar.service.LlmCallAuditService;
import teach.aistar.service.TtlCacheService;

import java.util.Map;

/**
 * LLM 调用监控与缓存指标
 */
@RestController
@RequestMapping({"/llm-monitor", "/api/llm-monitor"})
public class LlmMonitorController {

    private final LlmCallAuditService auditService;
    private final TtlCacheService cacheService;

    public LlmMonitorController(LlmCallAuditService auditService, TtlCacheService cacheService) {
        this.auditService = auditService;
        this.cacheService = cacheService;
    }

    @GetMapping("stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(auditService.stats());
    }

    @GetMapping("cache")
    public Result<Map<String, Object>> cache() {
        return Result.ok(cacheService.stats());
    }
}
