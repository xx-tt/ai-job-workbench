package teach.aistar.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.Application;
import teach.aistar.model.Result;
import teach.aistar.service.ApplicationService;

import java.util.List;
import java.util.Map;

/**
 * 投递追踪看板
 */
@RestController
@RequestMapping({"/application", "/api/application"})
public class ApplicationController {

    private final ApplicationService service;

    public ApplicationController(ApplicationService service) {
        this.service = service;
    }

    @GetMapping("list")
    public Result<List<Application>> list(@RequestParam(required = false) String stage) {
        return Result.ok(service.list(stage));
    }

    @GetMapping("stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(service.stats());
    }

    @GetMapping("{id}")
    public Result<Application> detail(@PathVariable Integer id) {
        return Result.ok(service.getById(id));
    }

    @PostMapping("save")
    public Result<Application> save(@RequestBody Application application) {
        return Result.ok("已保存", service.save(application));
    }

    @PutMapping("{id}")
    public Result<Application> update(@PathVariable Integer id, @RequestBody Application application) {
        return Result.ok("已更新", service.update(id, application));
    }

    /** 看板拖拽 / 下拉换列时只改阶段 */
    @PutMapping("{id}/stage")
    public Result<Void> moveStage(@PathVariable Integer id, @RequestParam String stage) {
        service.moveStage(id, stage);
        return Result.ok("已更新阶段", null);
    }

    @DeleteMapping("{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        service.delete(id);
        return Result.ok("已删除", null);
    }
}
