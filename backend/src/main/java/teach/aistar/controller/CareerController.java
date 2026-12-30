package teach.aistar.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.CareerPlan;
import teach.aistar.model.Result;
import teach.aistar.service.CareerService;

import java.util.List;
import java.util.Map;

/**
 * 页面5：AI 岗位推荐（岗位推荐 / 就业预测 / 薪资预测）
 */
@RestController
@RequestMapping({"/career", "/api/career"})
public class CareerController {

    private final CareerService careerService;

    public CareerController(CareerService careerService) {
        this.careerService = careerService;
    }

    /** 传简历 id，跑扣子 W5 生成推荐与预测 */
    @PostMapping("run")
    public Result<Map<String, Object>> run(@RequestBody RunRequest request) {
        return Result.ok("生成完成", careerService.run(request.resumeId()));
    }

    @GetMapping("list")
    public Result<List<CareerPlan>> list() {
        return Result.ok(careerService.list());
    }

    /** 近期岗位薪资行情（内置参考数据，滚动展示用） */
    @GetMapping("market")
    public Result<Map<String, Object>> market() {
        return Result.ok(careerService.market());
    }

    @GetMapping("{id}")
    public Result<CareerPlan> detail(@PathVariable Integer id) {
        return Result.ok(careerService.getById(id));
    }

    @DeleteMapping("{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        careerService.delete(id);
        return Result.ok("已删除", null);
    }

    public record RunRequest(Integer resumeId) {
    }
}
