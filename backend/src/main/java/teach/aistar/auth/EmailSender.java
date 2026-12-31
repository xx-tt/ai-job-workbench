package teach.aistar.auth;

import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * 邮件发送封装：
 * - MAIL_USERNAME + MAIL_AUTH_CODE 已配置 → QQ 邮箱 SMTP（465 SSL）发送真实邮件；
 * - 未配置 → 日志模式：验证码打印到控制台，本地演示不依赖 SMTP。
 * <p>
 * QQ 邮箱授权码获取：网页版邮箱 → 设置 → 账户 → 开启「IMAP/SMTP 服务」→ 生成授权码（16 位字母）。
 */
@Component
public class EmailSender {

    private static final Logger log = LoggerFactory.getLogger(EmailSender.class);

    private final AuthProperties properties;
    /** 惰性构建；未配置 SMTP 时为 null */
    private volatile JavaMailSenderImpl mailSender;

    public EmailSender(AuthProperties properties) {
        this.properties = properties;
    }

    /** 是否已配置真实 SMTP */
    public boolean isConfigured() {
        return properties.getMailUsername() != null && !properties.getMailUsername().isBlank()
                && properties.getMailAuthCode() != null && !properties.getMailAuthCode().isBlank();
    }

    /** 发送验证码邮件；SMTP 发送失败抛出运行时异常，由调用方统一转成友好错误 */
    public void sendVerificationCode(String to, String code) {
        if (!isConfigured()) {
            log.info("[日志模式] 未配置 SMTP（MAIL_USERNAME / MAIL_AUTH_CODE 为空），{} 的验证码为 {}，{} 分钟内有效",
                    to, code, properties.getEmailCodeTtlMinutes());
            return;
        }
        try {
            JavaMailSenderImpl sender = obtainSender();
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(new InternetAddress(properties.getMailUsername(), "AI 求职工作台", StandardCharsets.UTF_8.name()));
            helper.setTo(to);
            helper.setSubject("登录验证码：" + code);
            helper.setText("""
                    <div style="max-width:420px;margin:0 auto;font-family:'Microsoft YaHei',sans-serif;">
                      <h2 style="color:#1f3352;margin-bottom:4px;">AI 智能求职工作台</h2>
                      <p style="color:#64748b;font-size:13px;">你正在使用邮箱验证码登录，本次验证码为：</p>
                      <p style="font-size:30px;font-weight:700;letter-spacing:8px;color:#165dff;margin:12px 0;">%s</p>
                      <p style="color:#64748b;font-size:13px;">验证码 %d 分钟内有效。若非本人操作，请忽略本邮件。</p>
                    </div>
                    """.formatted(code, properties.getEmailCodeTtlMinutes()), true);
            sender.send(message);
            log.info("验证码邮件已发送 to={}", to);
        } catch (Exception e) {
            log.error("验证码邮件发送失败 to={}: {}", to, e.getMessage());
            throw new IllegalStateException("验证码邮件发送失败，请稍后再试", e);
        }
    }

    private JavaMailSenderImpl obtainSender() {
        JavaMailSenderImpl sender = this.mailSender;
        if (sender == null) {
            synchronized (this) {
                sender = this.mailSender;
                if (sender == null) {
                    sender = new JavaMailSenderImpl();
                    sender.setHost(properties.getMailHost());
                    sender.setPort(properties.getMailPort());
                    sender.setUsername(properties.getMailUsername());
                    sender.setPassword(properties.getMailAuthCode());
                    sender.setDefaultEncoding(StandardCharsets.UTF_8.name());
                    Properties props = sender.getJavaMailProperties();
                    props.put("mail.smtp.auth", "true");
                    props.put("mail.smtp.ssl.enable", "true");
                    props.put("mail.smtp.connectiontimeout", "5000");
                    props.put("mail.smtp.timeout", "10000");
                    props.put("mail.smtp.writetimeout", "10000");
                    this.mailSender = sender;
                }
            }
        }
        return sender;
    }
}
