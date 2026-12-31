package teach.aistar.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PutMapping;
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

    /** 近期岗位薪资行情（按登录账号隔离，首次访问自动播种默认行情） */
    @GetMapping("market")
    public Result<Map<String, Object>> market() {
        return Result.ok(careerService.market());
    }

    /** 新增一条行情（收录搜索引擎看到的岗位，可选带来源网址） */
    @PostMapping("market")
    public Result<teach.aistar.model.JobMarket> addMarket(@RequestBody Map<String, String> body) {
        return Result.ok("已添加", careerService.addMarketRow(body));
    }

    /** 编辑一条行情 */
    @PutMapping("market/{id}")
    public Result<teach.aistar.model.JobMarket> updateMarket(@PathVariable Integer id,
                                                             @RequestBody Map<String, String> body) {
        return Result.ok("已保存", careerService.updateMarketRow(id, body));
    }

    /** 删除一条行情 */
    @DeleteMapping("market/{id}")
    public Result<Void> deleteMarket(@PathVariable Integer id) {
        careerService.deleteMarketRow(id);
        return Result.ok("已删除", null);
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
