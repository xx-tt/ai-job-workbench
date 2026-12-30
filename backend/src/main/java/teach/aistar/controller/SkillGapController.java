package teach.aistar.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.Result;
import teach.aistar.service.SkillGapService;

import java.util.Map;

/**
 * 技能缺口清单：从历次匹配的 gap_points 汇总而来，支持勾选「已补齐」
 */
@RestController
@RequestMapping({"/skill", "/api/skill"})
public class SkillGapController {

    private final SkillGapService service;

    public SkillGapController(SkillGapService service) {
        this.service = service;
    }

    @GetMapping("gaps")
    public Result<Map<String, Object>> gaps() {
        return Result.ok(service.aggregate());
    }

    @PostMapping("toggle")
    public Result<Map<String, Object>> toggle(@RequestBody ToggleRequest request) {
        return Result.ok("已更新", service.toggle(request.name(), request.done()));
    }

    public record ToggleRequest(String name, Boolean done) {
    }
}
