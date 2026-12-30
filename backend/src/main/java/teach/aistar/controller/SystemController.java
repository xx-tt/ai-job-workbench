package teach.aistar.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.Result;
import teach.aistar.service.SystemService;

import java.util.Map;

/**
 * 设置页接口：/system/info 配置概览，/system/selfcheck 逐项自检
 */
@RestController
@RequestMapping({"/system", "/api/system"})
public class SystemController {

    private final SystemService service;

    public SystemController(SystemService service) {
        this.service = service;
    }

    @GetMapping("info")
    public Result<Map<String, Object>> info() {
        return Result.ok(service.info());
    }

    @GetMapping("selfcheck")
    public Result<Map<String, Object>> selfcheck() {
        return Result.ok(service.selfcheck());
    }

    /** 扣子连通性深度诊断：验证 PAT、run 权限、工作流发布状态与 app_id 配置 */
    @GetMapping("coze-diagnose")
    public Result<Map<String, Object>> cozeDiagnose() {
        return Result.ok(service.diagnoseCoze());
    }
}
