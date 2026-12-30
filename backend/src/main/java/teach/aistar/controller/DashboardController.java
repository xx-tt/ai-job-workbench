package teach.aistar.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.Result;
import teach.aistar.model.WeeklyReport;
import teach.aistar.service.DashboardService;

import java.util.Map;

/**
 * 页面4：AI 求职看板（统计 + AI 周报）
 */
@RestController
@RequestMapping({"/dashboard", "/api/dashboard"})
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(dashboardService.stats());
    }

    /** 生成 AI 周报（W4） */
    @PostMapping("report")
    public Result<Map<String, Object>> report(@RequestBody(required = false) ReportRequest request) {
        String period = request == null ? null : request.period();
        return Result.ok("周报已生成", dashboardService.generateReport(period));
    }

    @GetMapping("report/last")
    public Result<WeeklyReport> lastReport() {
        return Result.ok(dashboardService.latestReport());
    }

    /** 删除一份周报 */
    @DeleteMapping("report/{id}")
    public Result<Void> deleteReport(@PathVariable Integer id) {
        dashboardService.deleteReport(id);
        return Result.ok("已删除", null);
    }

    public record ReportRequest(String period) {
    }
}
