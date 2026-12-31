package teach.aistar.auth;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 认证相关配置（application.yml 的 app.auth 段）。
 * <p>
 * 默认密钥与默认管理员密码只用于本地演示，部署时务必通过环境变量 JWT_SECRET / ADMIN_PASSWORD 覆盖。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.auth")
public class AuthProperties {

    /** HS256 签名密钥 */
    private String jwtSecret = "change-me-in-production-ai-job-workbench-2026";

    /** 令牌有效期（小时） */
    private int tokenTtlHours = 24;

    /** 首次启动自动创建的管理员账号（仅当 jb_user 为空时生效） */
    private String adminUsername = "admin";

    private String adminPassword = "admin123456";

    /** 访客每日可用的 AI 体验次数（按访客会话 + 自然日计数） */
    private int guestDailyAiQuota = 3;

    /** 邮箱验证码有效期（分钟） */
    private int emailCodeTtlMinutes = 5;

    /** 同一邮箱重发冷却（秒） */
    private int emailSendCooldownSeconds = 60;

    /** 同一邮箱每日发送上限 */
    private int emailDailyLimitPerAddress = 10;

    /** 同一 IP 每日发送上限 */
    private int emailDailyLimitPerIp = 30;

    /** SMTP 参数：username 留空时自动降级为日志模式 */
    private String mailHost = "smtp.qq.com";

    private int mailPort = 465;

    private String mailUsername = "";

    /** QQ 邮箱授权码（非登录密码） */
    private String mailAuthCode = "";
}
