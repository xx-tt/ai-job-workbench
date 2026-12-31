package teach.aistar.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录上下文里保存的当前身份。
 * <p>
 * ownerId 是数据隔离键：普通用户即自己的 id；访客（guest）解析为演示数据集的归属账号（管理员），
 * 因此访客读到的是演示数据，而写接口由拦截器统一拦掉。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthUser {

    /** 账号 id；访客会话不落库，为 null */
    private Integer userId;

    private String username;

    /** admin / user / guest */
    private String role;

    /** 数据归属账号 id（Mapper 默认方法通过 AuthContext.ownerId() 取这个值） */
    private Integer ownerId;

    /** 访客会话 id（仅 guest 有，用于每日 AI 体验配额计数） */
    private String guestId;

    /** 过期时间（epoch 秒） */
    private Long expiresAt;

    /** 是否已设置登录密码（验证码自动注册为 false，登录后可补设） */
    private boolean hasPassword = true;

    public boolean isGuest() {
        return "guest".equals(role);
    }

    public boolean isAdmin() {
        return "admin".equals(role);
    }
}
