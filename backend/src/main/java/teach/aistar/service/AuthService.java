package teach.aistar.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import teach.aistar.auth.AuthContext;
import teach.aistar.auth.AuthException;
import teach.aistar.auth.AuthUser;
import teach.aistar.auth.EmailCodeService;
import teach.aistar.auth.GuestQuotaService;
import teach.aistar.auth.JwtUtils;
import teach.aistar.auth.LoginAttemptService;
import teach.aistar.mapper.UserMapper;
import teach.aistar.model.User;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 认证服务：注册 / 登录 / 一键体验（访客）/ 当前身份查询。
 * <p>
 * 访客不落库：每次「一键体验」签发一个带随机 guestId 的短时会话令牌，
 * 数据归属指向演示数据集（管理员账号），每日 AI 体验次数由 GuestQuotaService 计数。
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,24}$");

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final GuestQuotaService quotaService;
    private final LoginAttemptService loginAttemptService;
    private final EmailCodeService emailCodeService;
    /** 与真实哈希同构的占位哈希：账号不存在时也做一次 BCrypt 比对，拉平响应耗时，防用户名枚举 */
    private final String dummyPasswordHash;

    public AuthService(UserMapper userMapper, PasswordEncoder passwordEncoder,
                       JwtUtils jwtUtils, GuestQuotaService quotaService,
                       LoginAttemptService loginAttemptService, EmailCodeService emailCodeService) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
        this.quotaService = quotaService;
        this.loginAttemptService = loginAttemptService;
        this.emailCodeService = emailCodeService;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public Map<String, Object> register(String username, String password, String nickname) {
        String name = username == null ? "" : username.trim();
        if (!USERNAME_PATTERN.matcher(name).matches()) {
            throw new AuthException(400, "用户名需为 3-24 位字母、数字或下划线");
        }
        validatePassword(name, password);
        if (userMapper.findByUsername(name) != null) {
            throw new AuthException(409, "用户名已被注册，换一个试试");
        }
        User user = new User();
        user.setUsername(name);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setNickname(nickname == null || nickname.isBlank() ? name : nickname.trim());
        user.setRole("user");
        user.setStatus(1);
        userMapper.save(user);
        log.info("新用户注册 id={} username={}", user.getId(), name);
        return session(toAuthUser(user), "注册成功");
    }

    /**
     * 登录核验：
     * 1) 先查登录节流（同「用户名 + IP」15 分钟窗口内失败 10 次即锁定，返回 429）；
     * 2) 按 username 到 jb_user 找账号，用 BCrypt 比对 password 与库中 password_hash（单向哈希，库中无明文）；
     * 3) 账号不存在时对占位哈希做一次等价 BCrypt 比对再返回，避免响应耗时暴露「用户名是否存在」；
     * 4) 密码通过后才检查账号状态，停用账号不向未持有密码的人暴露存在性；
     * 5) 失败写节流与审计日志（只记用户名与来源 IP，绝不记录密码）。
     */
    public Map<String, Object> login(String username, String password, String clientIp) {
        String name = username == null ? "" : username.trim();
        String attemptKey = name.toLowerCase() + "|" + (clientIp == null || clientIp.isBlank() ? "-" : clientIp);
        if (loginAttemptService.isBlocked(attemptKey)) {
            log.warn("登录已被节流 username={} ip={}", name, clientIp);
            throw new AuthException(429, "登录失败次数过多，请 15 分钟后再试");
        }
        User user = name.isEmpty() ? null : userMapper.findByUsername(name);
        boolean matched = user != null && password != null
                && passwordEncoder.matches(password, user.getPasswordHash());
        if (!matched) {
            // 账号不存在也做一次真实成本相同的 BCrypt 比对，让「用户名不存在」与「密码错误」耗时一致
            passwordEncoder.matches(password == null ? "" : password, dummyPasswordHash);
            loginAttemptService.recordFailure(attemptKey);
            log.warn("登录失败 username={} ip={}", name, clientIp);
            throw new AuthException(401, "用户名或密码错误");
        }
        loginAttemptService.recordSuccess(attemptKey);
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new AuthException(403, "账号已停用，请联系管理员");
        }
        return session(toAuthUser(user), "登录成功");
    }

    /**
     * 发送邮箱验证码（委托 EmailCodeService，含冷却与限额）
     */
    public void requestEmailCode(String email, String clientIp) {
        emailCodeService.send(email, clientIp);
    }

    /**
     * 邮箱验证码登录：
     * - 验证码核验通过即证明邮箱持有权；邮箱未注册时自动创建账号（无感注册）；
     * - 已停用账号拒绝登录；新账号角色 user，用户名从邮箱前缀派生并保证唯一。
     */
    public Map<String, Object> loginByEmail(String email, String code, String clientIp) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        emailCodeService.verify(normalized, code, clientIp);

        User user = userMapper.findByEmail(normalized);
        if (user == null) {
            user = createEmailUser(normalized);
            log.info("邮箱验证码登录自动注册 id={} email={}", user.getId(), EmailCodeService.maskEmail(normalized));
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new AuthException(403, "账号已停用，请联系管理员");
        }
        return session(toAuthUser(user), "登录成功");
    }

    /** 由邮箱创建新账号：用户名取邮箱前缀（非法字符转下划线，重名追加序号） */
    private User createEmailUser(String email) {
        String local = email.substring(0, email.indexOf('@'));
        String base = local.replaceAll("[^A-Za-z0-9_]", "_");
        if (base.length() < 3) {
            base = "user_" + base;
        }
        if (base.length() > 20) {
            base = base.substring(0, 20);
        }
        String username = base;
        int suffix = 1;
        while (userMapper.findByUsername(username) != null) {
            username = (base + suffix++);
            if (username.length() > 24) {
                username = username.substring(0, 20) + suffix;
            }
        }
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setNickname(local);
        user.setEmail(email);
        user.setRole("user");
        user.setStatus(1);
        userMapper.save(user);
        return user;
    }

    /** 一键体验：签发访客会话，读取演示数据集（管理员账号的数据），写操作受限于只读策略 */
    public Map<String, Object> demo() {
        Integer demoOwnerId = userMapper.findFirstAdminId();
        if (demoOwnerId == null) {
            throw new IllegalStateException("演示数据集尚未初始化：请先执行 sql/04-auth-migration.sql 并启动一次服务");
        }
        String guestId = UUID.randomUUID().toString().replace("-", "");
        AuthUser guest = AuthUser.builder()
                .userId(null)
                .username("访客体验")
                .role("guest")
                .ownerId(demoOwnerId)
                .guestId(guestId)
                .build();
        log.info("访客一键体验 guestId={}", guestId.substring(0, 8));
        return session(guest, "已进入访客体验");
    }

    /** 当前登录身份 + 访客剩余配额 */
    public Map<String, Object> me() {
        AuthUser current = AuthContext.get();
        if (current == null) {
            throw new AuthException(401, "未登录或登录已过期，请先登录");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("user", userView(current));
        if (current.isGuest()) {
            out.put("guestQuota", quotaView(current.getGuestId()));
        }
        return out;
    }

    private Map<String, Object> session(AuthUser user, String message) {
        String token = jwtUtils.issue(user);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("message", message);
        out.put("token", token);
        out.put("tokenType", "Bearer");
        out.put("expiresAt", user.getExpiresAt());
        out.put("ttlSeconds", jwtUtils.getTtlSeconds());
        out.put("user", userView(user));
        if (user.isGuest()) {
            out.put("guestQuota", quotaView(user.getGuestId()));
        }
        return out;
    }

    private Map<String, Object> userView(AuthUser user) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", user.getUserId());
        view.put("username", user.getUsername());
        view.put("role", user.getRole());
        view.put("roleLabel", roleLabel(user.getRole()));
        return view;
    }

    private Map<String, Object> quotaView(String guestId) {
        Map<String, Object> quota = new LinkedHashMap<>();
        quota.put("limit", quotaService.limit());
        quota.put("remaining", quotaService.remaining(guestId));
        return quota;
    }

    private AuthUser toAuthUser(User user) {
        return AuthUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .role(user.getRole() == null ? "user" : user.getRole())
                .ownerId(user.getId())
                .build();
    }

    /** 注册密码策略：8-64 位，必须同时包含字母与数字，且不能与用户名相同 */
    private void validatePassword(String username, String password) {
        if (password == null || password.length() < 8 || password.length() > 64) {
            throw new AuthException(400, "密码长度需为 8-64 位");
        }
        if (!password.matches(".*[A-Za-z].*") || !password.matches(".*[0-9].*")) {
            throw new AuthException(400, "密码需同时包含字母和数字");
        }
        if (username != null && password.equalsIgnoreCase(username)) {
            throw new AuthException(400, "密码不能与用户名相同");
        }
    }

    private String roleLabel(String role) {
        if ("admin".equals(role)) {
            return "管理员";
        }
        if ("guest".equals(role)) {
            return "访客体验";
        }
        return "用户";
    }
}
