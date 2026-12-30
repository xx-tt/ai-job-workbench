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
import org.springframework.web.multipart.MultipartFile;
import teach.aistar.model.Resume;
import teach.aistar.model.Result;
import teach.aistar.service.ResumeService;

import java.util.List;
import java.util.Map;

/**
 * 页面1：AI 简历解析
 * <p>
 * 前端走 vite 代理 /api 前缀被去掉，所以这里同时映射 /resume 与 /api/resume。
 */
@RestController
@RequestMapping({"/resume", "/api/resume"})
public class ResumeController {

    private final ResumeService resumeService;

    public ResumeController(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    /** 上传 PDF 简历并调用扣子 W1 解析（preview=true 时只回传解析结果，等页面确认后再入库） */
    @PostMapping("upload")
    public Result<Map<String, Object>> upload(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "preview", defaultValue = "true") boolean preview) {
        return Result.ok(preview ? "解析完成，待确认入库" : "解析完成", resumeService.uploadAndParse(files, preview));
    }

    /** 确认入库：接收解析预览页确认（或修正）后的字段 */
    @PostMapping("save")
    public Result<List<Resume>> save(@RequestBody List<Resume> list) {
        return Result.ok("已入库", resumeService.saveParsed(list));
    }

    /** 在线编辑简历 */
    @PutMapping("{id}")
    public Result<Resume> update(@PathVariable Integer id, @RequestBody Resume payload) {
        return Result.ok("已保存", resumeService.update(id, payload));
    }

    @GetMapping("list")
    public Result<List<Resume>> list() {
        return Result.ok(resumeService.list());
    }

    @GetMapping("{id}")
    public Result<Resume> detail(@PathVariable Integer id) {
        return Result.ok(resumeService.getMaskedById(id));
    }

    /**
     * 按需揭示：编辑/核对确需手机号、邮箱原文时调用，后端留一条审计日志。
     * 列表、详情、入库回执一律返回脱敏副本，所以正常浏览不会碰到明文。
     */
    @GetMapping("{id}/reveal")
    public Result<Resume> reveal(@PathVariable Integer id) {
        return Result.ok("已按需显示完整信息（本次查看已记录审计）", resumeService.reveal(id));
    }

    /** 删除简历 */
    @DeleteMapping("{id}")
    public Result<Void> delete(@PathVariable Integer id) {
        resumeService.delete(id);
        return Result.ok("已删除", null);
    }
}
