package teach.aistar.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.JobMatch;
import teach.aistar.model.Result;
import teach.aistar.service.MatchService;

import java.util.List;
import java.util.Map;

/**
 * 页面2：AI 岗位匹配
 */
@RestController
@RequestMapping({"/match", "/api/match"})
public class MatchController {

    private final MatchService matchService;

    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    /** 传简历 id + JD 文本，跑扣子 W2 */
    @PostMapping("run")
    public Result<Map<String, Object>> run(@RequestBody MatchRequest request) {
        return Result.ok("匹配完成", matchService.run(request.resumeId(), request.jdText()));
    }

    @GetMapping("list")
    public Result<List<JobMatch>> list() {
        return Result.ok(matchService.list());
    }

    @GetMapping("{id}")
    public Result<JobMatch> detail(@PathVariable Integer id) {
        return Result.ok(matchService.getById(id));
    }

    /** 删除匹配记录 */
    @DeleteMapping("{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        matchService.delete(id);
        return Result.ok("已删除", null);
    }

    public record MatchRequest(Integer resumeId, String jdText) {
    }
}
