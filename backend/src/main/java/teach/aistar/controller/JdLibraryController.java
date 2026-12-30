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
import teach.aistar.model.JdTemplate;
import teach.aistar.model.Result;
import teach.aistar.service.JdLibraryService;

import java.util.List;

/**
 * JD 库：常用岗位 JD 模板管理
 */
@RestController
@RequestMapping({"/jd", "/api/jd"})
public class JdLibraryController {

    private final JdLibraryService service;

    public JdLibraryController(JdLibraryService service) {
        this.service = service;
    }

    @GetMapping("list")
    public Result<List<JdTemplate>> list(@RequestParam(required = false) String keyword) {
        return Result.ok(service.list(keyword));
    }

    @GetMapping("{id}")
    public Result<JdTemplate> detail(@PathVariable Integer id) {
        return Result.ok(service.getById(id));
    }

    @PostMapping("save")
    public Result<JdTemplate> save(@RequestBody JdTemplate template) {
        return Result.ok("已保存", service.save(template));
    }

    @PutMapping("{id}")
    public Result<JdTemplate> update(@PathVariable Integer id, @RequestBody JdTemplate template) {
        return Result.ok("已更新", service.update(id, template));
    }

    @DeleteMapping("{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        service.delete(id);
        return Result.ok("已删除", null);
    }
}
