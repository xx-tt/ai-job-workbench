package teach.aistar.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.Result;
import teach.aistar.service.AssistantService;

import java.util.Map;

/**
 * 站内 AI 助手：悬浮窗对话（转发扣子智能体）
 */
@RestController
@RequestMapping({"/assistant", "/api/assistant"})
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    /** 智能体是否已配置，前端用来决定要不要显示悬浮窗 */
    @GetMapping("status")
    public Result<Map<String, Object>> status() {
        return Result.ok(Map.of("enabled", assistantService.configured()));
    }

    @PostMapping("chat")
    public Result<Map<String, Object>> chat(@RequestBody ChatRequest request) {
        return Result.ok("ok", assistantService.chat(request.message(), request.conversationId(), request.context()));
    }

    public record ChatRequest(String message, String conversationId, String context) {
    }
}
