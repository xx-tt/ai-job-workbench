package teach.aistar.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工作台账号 jb_user（passwordHash 只用于服务端校验，不直接返回给前端）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;

    private String username;

    /** BCrypt 密码哈希 */
    private String passwordHash;

    private String nickname;

    /** 绑定邮箱（唯一；邮箱验证码登录的凭据） */
    private String email;

    /** admin / user / guest */
    private String role;

    /** 1=正常 0=停用 */
    private Integer status;

    /** 是否已设置登录密码：1=是 0=否（验证码自动注册，待补设） NULL=存量账号视为有 */
    private Integer hasPassword;

    private LocalDateTime createTime;
}
