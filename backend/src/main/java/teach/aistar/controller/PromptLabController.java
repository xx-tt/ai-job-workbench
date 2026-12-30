package teach.aistar.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.PromptEvalCase;
import teach.aistar.model.PromptVersion;
import teach.aistar.model.Result;
import teach.aistar.service.PromptLabService;

import java.util.Map;

/**
 * Prompt 评测台：版本管理、用例管理、契约评测与历史记录
 * <p>
 * 沿用双前缀风格：开发态 Vite 代理剥离 /api，直连后端也能调 /api/prompt-lab/*
 */
@RestController
@RequestMapping({"/prompt-lab", "/api/prompt-lab"})
public class PromptLabController {

    private final PromptLabService service;

    public PromptLabController(PromptLabService service) {
        this.service = service;
    }

    @GetMapping("overview")
    public Result<Map<String, Object>> overview() {
        return Result.ok(service.overview());
    }

    @GetMapping("versions")
    public Result<?> versions(@RequestParam(required = false) String scene) {
        return Result.ok(service.listVersions(scene));
    }

    @PostMapping("versions")
    public Result<PromptVersion> saveVersion(@RequestBody PromptVersion version) {
        return Result.ok("已保存 Prompt 版本", service.saveVersion(version));
    }

    @PatchMapping("versions/{id}/status")
    public Result<Map<String, Object>> updateStatus(@PathVariable Integer id,
                                                    @RequestParam String status) {
        return Result.ok(Map.of("updated", service.updateVersionStatus(id, status)));
    }

    @GetMapping("cases")
    public Result<?> cases(@RequestParam(required = false) String scene) {
        return Result.ok(service.listCases(scene));
    }

    @PostMapping("cases")
    public Result<PromptEvalCase> saveCase(@RequestBody PromptEvalCase evalCase) {
        return Result.ok("已保存评测用例", service.saveCase(evalCase));
    }

    /** 运行一轮评测：mode=sample 本地规则回归（默认），mode=live 调用真实工作流 */
    @PostMapping("eval")
    public Result<Map<String, Object>> runEval(@RequestParam(required = false) String scene,
                                               @RequestParam(required = false) Integer versionId,
                                               @RequestParam(defaultValue = "sample") String mode) {
        return Result.ok("评测完成", service.runEval(scene, versionId, mode));
    }

    @GetMapping("runs")
    public Result<?> runs(@RequestParam(defaultValue = "30") int limit) {
        return Result.ok(service.recentRuns(limit));
    }
}
