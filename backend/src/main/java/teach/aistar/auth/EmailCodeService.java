package teach.aistar.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import teach.aistar.mapper.EmailCodeMapper;
import teach.aistar.model.EmailCode;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 邮箱验证码：发送与校验。
 * <p>
 * 防滥用设计：
 * - 发送侧：格式校验 + 一次性邮箱域名黑名单；同邮箱 60 秒冷却；同邮箱每日 10 封、同 IP 每日 30 封；
 * - 存储侧：只存 BCrypt 哈希，库中无明文验证码；
 * - 校验侧：5 分钟有效；错 5 次作废该邮箱全部未使用验证码；校验失败计入登录节流（防在线爆破）。
 */
@Service
public class EmailCodeService {

    private static final Logger log = LoggerFactory.getLogger(EmailCodeService.class);

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    /** 常见一次性 / 临时邮箱域名（黑名单按需补充） */
    private static final Set<String> DISPOSABLE_DOMAINS = Set.of(
            "mailinator.com", "10minutemail.com", "temp-mail.org", "yopmail.com",
            "guerrillamail.com", "trashmail.com", "getnada.com", "dispostable.com");

    /** 验证码错误尝试上限：达到后作废该邮箱全部未使用验证码 */
    public static final int MAX_ATTEMPTS = 5;

    private final EmailCodeMapper emailCodeMapper;
    private final EmailSender emailSender;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties properties;
    private final LoginAttemptService loginAttemptService;
    private final SecureRandom random = new SecureRandom();

    public EmailCodeService(EmailCodeMapper emailCodeMapper, EmailSender emailSender,
                            PasswordEncoder passwordEncoder, AuthProperties properties,
                            LoginAttemptService loginAttemptService) {
        this.emailCodeMapper = emailCodeMapper;
        this.emailSender = emailSender;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.loginAttemptService = loginAttemptService;
    }

    /**
     * 发送验证码。通过返回 null；失败抛 AuthException（带 4xx 状态码与原因）。
     */
    public void send(String rawEmail, String clientIp) {
        String email = normalize(rawEmail);
        validateFormat(email);

        LocalDateTime now = LocalDateTime.now();
        // 冷却：60 秒内已发过
        EmailCode latest = emailCodeMapper.findLatestByEmail(email);
        if (latest != null && latest.getCreateTime() != null) {
            long since = Duration.between(latest.getCreateTime(), now).getSeconds();
            if (since >= 0 && since < properties.getEmailSendCooldownSeconds()) {
                long wait = properties.getEmailSendCooldownSeconds() - since;
                throw new AuthException(429, "发送太频繁，请 " + wait + " 秒后再试");
            }
        }
        // 每日限额：同邮箱 / 同 IP
        LocalDateTime startOfDay = now.toLocalDate().atStartOfDay();
        if (emailCodeMapper.countTodayByEmail(email, startOfDay) >= properties.getEmailDailyLimitPerAddress()) {
            throw new AuthException(429, "该邮箱今日验证码发送次数已达上限，请明天再试");
        }
        if (clientIp != null && !clientIp.isBlank()
                && emailCodeMapper.countTodayByIp(clientIp, startOfDay) >= properties.getEmailDailyLimitPerIp()) {
            log.warn("IP 验证码日限额触发 ip={}", clientIp);
            throw new AuthException(429, "当前网络验证码发送次数已达上限，请明天再试");
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        EmailCode record = new EmailCode();
        record.setEmail(email);
        record.setCodeHash(passwordEncoder.encode(code));
        record.setPurpose("login");
        record.setSenderIp(clientIp);
        record.setExpireTime(now.plusMinutes(properties.getEmailCodeTtlMinutes()));
        emailCodeMapper.save(record);

        try {
            emailSender.sendVerificationCode(email, code);
        } catch (RuntimeException e) {
            throw new AuthException(502, e.getMessage() == null ? "验证码发送失败，请稍后再试" : e.getMessage());
        }
        log.info("邮箱验证码已发出 email={} ip={} mode={}", maskEmail(email), clientIp,
                emailSender.isConfigured() ? "smtp" : "log");
    }

    /**
     * 校验验证码：正确返回 true（并核销）；错误计入尝试次数，达到上限作废并抛 401。
     */
    public boolean verify(String rawEmail, String code, String clientIp) {
        String email = normalize(rawEmail);
        if (email.isEmpty() || code == null || code.isBlank()) {
            throw new AuthException(400, "请输入邮箱和验证码");
        }
        String attemptKey = "email|" + email + "|" + (clientIp == null ? "-" : clientIp);
        if (loginAttemptService.isBlocked(attemptKey)) {
            throw new AuthException(429, "验证码错误次数过多，请 15 分钟后再试");
        }

        EmailCode active = emailCodeMapper.findActiveByEmail(email, LocalDateTime.now());
        if (active == null) {
            loginAttemptService.recordFailure(attemptKey);
            throw new AuthException(401, "验证码无效或已过期，请重新获取");
        }
        if (passwordEncoder.matches(code.trim(), active.getCodeHash())) {
            emailCodeMapper.markUsed(active.getId());
            loginAttemptService.recordSuccess(attemptKey);
            return true;
        }
        emailCodeMapper.incrementAttempts(active.getId());
        loginAttemptService.recordFailure(attemptKey);
        int attempts = (active.getAttemptCount() == null ? 0 : active.getAttemptCount()) + 1;
        if (attempts >= MAX_ATTEMPTS) {
            emailCodeMapper.invalidateAllByEmail(email);
            log.warn("验证码错误次数达上限，全部作废 email={}", maskEmail(email));
            throw new AuthException(401, "验证码错误次数过多已作废，请重新获取");
        }
        throw new AuthException(401, "验证码错误，还可尝试 " + (MAX_ATTEMPTS - attempts) + " 次");
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    private void validateFormat(String email) {
        if (email.isEmpty() || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new AuthException(400, "邮箱格式不正确");
        }
        String domain = email.substring(email.indexOf('@') + 1);
        if (DISPOSABLE_DOMAINS.contains(domain)) {
            throw new AuthException(400, "不支持临时邮箱，请使用常用邮箱注册");
        }
    }

    /** 日志与提示用掩码：a***b@qq.com */
    public static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        String local = email.substring(0, at);
        String visible = local.substring(0, Math.min(1, local.length()));
        return visible + "***" + email.substring(at);
    }
}
