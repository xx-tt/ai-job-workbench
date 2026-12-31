package teach.aistar.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import teach.aistar.model.Result;
import teach.aistar.service.AuthService;

import java.util.Map;

/**
 * 认证接口：登录 / 注册 / 一键体验 / 当前身份 / 退出。
 * <p>
 * 登录、注册、一键体验为免登录接口；/me 与 /logout 需要携带 Authorization: Bearer 令牌。
 */
@RestController
@RequestMapping({"/auth", "/api/auth"})
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("register")
    public Result<Map<String, Object>> register(@RequestBody Map<String, String> body) {
        Map<String, Object> data = authService.register(
                value(body, "username"), value(body, "password"), value(body, "nickname"));
        return Result.ok(data.get("message") == null ? "注册成功" : String.valueOf(data.get("message")), data);
    }

    @PostMapping("login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> body, HttpServletRequest request) {
        Map<String, Object> data = authService.login(
                value(body, "username"), value(body, "password"), clientIp(request));
        return Result.ok("登录成功", data);
    }

    /** 一键体验：无需注册，直接签发只读访客令牌（每日少量 AI 体验） */
    @PostMapping("demo")
    public Result<Map<String, Object>> demo() {
        Map<String, Object> data = authService.demo();
        return Result.ok("已进入访客体验", data);
    }

    @GetMapping("me")
    public Result<Map<String, Object>> me() {
        return Result.ok(authService.me());
    }

    /** 无状态 JWT：退出只需前端丢弃令牌，这里保留接口以便统一调用与埋点 */
    @PostMapping("logout")
    public Result<Void> logout() {
        return Result.ok("已退出登录", null);
    }

    private String value(Map<String, String> body, String key) {
        return body == null ? null : body.get(key);
    }

    /** 登录节流的身份键：优先取反代透传的真实 IP，取不到回落 remoteAddr */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
