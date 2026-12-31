package teach.aistar.auth;

/**
 * 请求级登录上下文（ThreadLocal）。
 * <p>
 * 由 AuthInterceptor 解析 JWT 后写入、请求结束时清除；
 * 各 Mapper 的默认方法用它给 SQL 注入 owner_id，避免每个 Service 都手写归属参数。
 */
public final class AuthContext {

    private static final ThreadLocal<AuthUser> HOLDER = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(AuthUser user) {
        HOLDER.set(user);
    }

    public static AuthUser get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    /** 数据归属账号 id；未登录（如单元测试直接调 Mapper）时直接报错，避免宽松兜底导致越权 */
    public static Integer ownerId() {
        AuthUser user = HOLDER.get();
        if (user == null || user.getOwnerId() == null) {
            throw new IllegalStateException("无登录上下文，无法确定数据归属");
        }
        return user.getOwnerId();
    }

    public static boolean isGuest() {
        AuthUser user = HOLDER.get();
        return user != null && user.isGuest();
    }

    public static boolean isAdmin() {
        AuthUser user = HOLDER.get();
        return user != null && user.isAdmin();
    }
}
