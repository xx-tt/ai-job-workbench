package teach.aistar.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.Result;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 健康检查：/health 与 /api/health 双映射，方便直连和代理两种访问方式
 */
@RestController
@RequestMapping({"/health", "/api/health"})
public class HealthController {

    @GetMapping
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new HashMap<>();
        data.put("app", "AI 智能求职工作台");
        data.put("status", "UP");
        data.put("time", LocalDateTime.now().toString());
        return Result.ok("服务正常", data);
    }
}
