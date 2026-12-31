package teach.aistar.auth;

import com.alibaba.fastjson2.JSON;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import teach.aistar.model.Result;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 统一认证拦截器：
 * 1) 公开接口（登录 / 注册 / 一键体验 / 健康检查）直接放行；
 * 2) 其余接口必须携带 Authorization: Bearer &lt;JWT&gt;，解析后写入 AuthContext；
 * 3) 访客账号只读 + 少量 AI 体验（每日配额），越权写操作返回 403，配额用尽返回 429。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final String BEARER = "Bearer ";

    private final JwtUtils jwtUtils;
    private final GuestQuotaService guestQuotaService;

    public AuthInterceptor(JwtUtils jwtUtils, GuestQuotaService guestQuotaService) {
        this.jwtUtils = jwtUtils;
        this.guestQuotaService = guestQuotaService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = GuestAccessPolicy.normalize(request.getRequestURI());
        if (GuestAccessPolicy.isPublic(path)) {
            return true;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(BEARER)) {
            return reject(response, 401, "未登录或登录已过期，请先登录");
        }
        AuthUser user;
        try {
            user = jwtUtils.parse(header.substring(BEARER.length()));
        } catch (IllegalArgumentException e) {
            return reject(response, 401, e.getMessage());
        }

        if (user.isGuest()) {
            String method = request.getMethod();
            boolean previewFalse = "/resume/upload".equals(path)
                    && "false".equalsIgnoreCase(request.getParameter("preview"));
            if (!GuestAccessPolicy.isGuestAllowed(method, path, previewFalse)) {
                if ("/resume/upload".equals(path) && previewFalse) {
                    return reject(response, 403, "访客仅可解析预览，确认入库请登录后操作");
                }
                return reject(response, 403, "访客体验账号为只读，登录后可执行此操作");
            }
            if (GuestAccessPolicy.isGuestAiEndpoint(method, path)) {
                if (!guestQuotaService.tryConsume(user.getGuestId())) {
                    return reject(response, 429,
                            "访客今日 AI 体验次数已用完（每天 " + guestQuotaService.limit() + " 次），登录后可继续使用");
                }
                response.setHeader("X-Guest-Quota-Remaining",
                        String.valueOf(guestQuotaService.remaining(user.getGuestId())));
            }
        }

        AuthContext.set(user);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        AuthContext.clear();
    }

    private boolean reject(HttpServletResponse response, int status, String msg) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(JSON.toJSONString(Result.fail(status, msg)));
        return false;
    }
}
