package teach.aistar.auth;

/**
 * 认证 / 授权类错误，带 HTTP 状态码（401 未登录、409 用户名冲突等）。
 */
public class AuthException extends RuntimeException {

    private final int status;

    public AuthException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
