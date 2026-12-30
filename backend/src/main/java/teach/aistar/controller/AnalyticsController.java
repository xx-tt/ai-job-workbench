package teach.aistar.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.Result;
import teach.aistar.service.AnalyticsService;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 数据分析页：一次请求返回全部分析数据（纯统计，不调用工作流）
 */
@RestController
@RequestMapping({"/analytics", "/api/analytics"})
public class AnalyticsController {

    private final AnalyticsService service;

    public AnalyticsController(AnalyticsService service) {
        this.service = service;
    }

    @GetMapping("summary")
    public Result<Map<String, Object>> summary() {
        Map<String, Object> data = new LinkedHashMap<>(service.summary());
        data.put("dataDate", service.today());
        return Result.ok(data);
    }
}
