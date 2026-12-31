package teach.aistar.auth;

import java.util.Locale;
import java.util.Set;

/**
 * 访问控制策略（纯函数，方便单测）：
 * <p>
 * - 游客只允许读接口与「AI 体验」类 POST（生成推荐 / 匹配 / 面试 / 周报 / 助手对话 / 简历解析预览）；
 * - 其余写操作（保存、编辑、删除、勾选、JD 维护、Prompt 评测写操作）一律 403；
 * - 路径同时兼容 /api 前缀与直连路径。
 */
public final class GuestAccessPolicy {

    /** 访客可调用的 AI 体验接口（均按次计入每日配额） */
    private static final Set<String> GUEST_AI_ENDPOINTS = Set.of(
            "/match/run",
            "/interview/generate",
            "/interview/submit",
            "/dashboard/report",
            "/career/run",
            "/assistant/chat",
            "/assistant/stream",
            "/resume/upload"
    );

    /** 免登录接口 */
    private static final Set<String> PUBLIC_ENDPOINTS = Set.of(
            "/health",
            "/auth/login",
            "/auth/register",
            "/auth/demo",
            "/auth/email-code",
            "/auth/email-login"
    );

    private GuestAccessPolicy() {
    }

    /** 去掉 /api 前缀，统一成控制器上的短路径 */
    public static String normalize(String uri) {
        if (uri == null || uri.isEmpty()) {
            return "/";
        }
        String path = uri;
        if (path.startsWith("/api/")) {
            path = path.substring(4);
        } else if (path.equals("/api")) {
            path = "/";
        }
        // 去掉末尾多余斜杠（保留根路径）
        while (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }

    public static boolean isPublic(String normalizedPath) {
        return PUBLIC_ENDPOINTS.contains(normalizedPath);
    }

    /** 是否需要登录（除公开接口外全部需要） */
    public static boolean requiresAuth(String normalizedPath) {
        return !isPublic(normalizedPath);
    }

    public static boolean isWriteMethod(String method) {
        if (method == null) {
            return false;
        }
        String m = method.toUpperCase(Locale.ROOT);
        return "POST".equals(m) || "PUT".equals(m) || "DELETE".equals(m) || "PATCH".equals(m);
    }

    /** 访客的该请求是否属于允许的 AI 体验（写方法里只有这些放行） */
    public static boolean isGuestAiEndpoint(String method, String normalizedPath) {
        return "POST".equalsIgnoreCase(method) && GUEST_AI_ENDPOINTS.contains(normalizedPath);
    }

    /** 访客是否允许发起本次请求 */
    public static boolean isGuestAllowed(String method, String normalizedPath, boolean previewFalse) {
        if (!isWriteMethod(method)) {
            return true;
        }
        if (!isGuestAiEndpoint(method, normalizedPath)) {
            return false;
        }
        // 简历上传：只允许解析预览（preview=true，默认），preview=false 会直接入库
        if ("/resume/upload".equals(normalizedPath) && previewFalse) {
            return false;
        }
        return true;
    }
}
