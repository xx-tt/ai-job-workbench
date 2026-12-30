package teach.aistar.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.Interview;
import teach.aistar.model.Result;
import teach.aistar.service.InterviewService;

import java.util.List;
import java.util.Map;

/**
 * 页面3：AI 模拟面试（出题 / 逐题评分两段）
 */
@RestController
@RequestMapping({"/interview", "/api/interview"})
public class InterviewController {

    private final InterviewService interviewService;

    public InterviewController(InterviewService interviewService) {
        this.interviewService = interviewService;
    }

    /** 生成面试题（W3 stage=generate） */
    @PostMapping("generate")
    public Result<Map<String, Object>> generate(@RequestBody GenerateRequest request) {
        return Result.ok("题目已生成", interviewService.generate(request.resumeId(), request.jdText()));
    }

    /** 提交作答并逐题评分（W3 stage=score） */
    @PostMapping("submit")
    public Result<Map<String, Object>> submit(@RequestBody SubmitRequest request) {
        return Result.ok("评分完成", interviewService.submit(request.interviewId(), request.answers()));
    }

    @GetMapping("list")
    public Result<List<Interview>> list() {
        return Result.ok(interviewService.list());
    }

    @GetMapping("{id}")
    public Result<Interview> detail(@PathVariable Integer id) {
        return Result.ok(interviewService.getById(id));
    }

    /** 删除面试记录 */
    @DeleteMapping("{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        interviewService.delete(id);
        return Result.ok("已删除", null);
    }

    public record GenerateRequest(Integer resumeId, String jdText) {
    }

    public record SubmitRequest(Integer interviewId, List<Map<String, String>> answers) {
    }
}
