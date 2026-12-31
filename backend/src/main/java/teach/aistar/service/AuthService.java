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
    /** 用户名也允许直接用邮箱（列宽 64，与 jb_user.username varchar(64) 对齐） */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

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
        boolean emailName = name.contains("@");
        if (emailName) {
            // 邮箱作用户名：统一小写存取，保证登录时不区分大小写
            name = name.toLowerCase();
            if (name.length() > 64 || !EMAIL_PATTERN.matcher(name).matches()) {
                throw new AuthException(400, "邮箱格式不正确");
            }
            // 该邮箱若已通过验证码登录注册过，引导走验证码入口，避免一箱两号
            if (userMapper.findByEmail(name) != null) {
                throw new AuthException(409, "该邮箱已注册过账号，请直接用邮箱验证码登录");
            }
        } else if (!USERNAME_PATTERN.matcher(name).matches()) {
            throw new AuthException(400, "用户名需为 3-24 位字母、数字或下划线，或直接使用邮箱");
        }
        validatePassword(name, password);
        if (userMapper.findByUsername(name) != null) {
            throw new AuthException(409, "用户名已被注册，换一个试试");
        }
        User user = new User();
        user.setUsername(name);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setHasPassword(1);
        String nick = nickname == null || nickname.isBlank() ? name : nickname.trim();
        // 昵称规则很宽松：3-32 个任意字符（中文/字母/数字/符号皆可），留空默认用用户名
        if (nick.length() > 32) {
            throw new AuthException(400, "昵称最长 32 个字");
        }
        if (nick.length() < 3) {
            throw new AuthException(400, "昵称至少 3 个字，或留空默认用用户名");
        }
        user.setNickname(nick);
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
        if (name.contains("@")) {
            // 邮箱作用户名注册时统一存小写，登录侧同样归一化再查库
            name = name.toLowerCase();
        }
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
        user.setHasPassword(0);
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

    /**
     * 补设 / 修改登录密码：
     * - 未设置过密码（邮箱验证码自动注册）：验证码登录已证明邮箱持有权，直接设置新密码；
     * - 已设置过密码：必须先验原密码，防止令牌被窃后直接改密接管账号；
     * - 新密码走注册同款策略（8-64 位、含字母和数字、不与用户名相同）。
     */
    public Map<String, Object> setPassword(AuthUser principal, String oldPassword, String newPassword) {
        if (principal == null || principal.isGuest()) {
            throw new AuthException(403, "访客体验账号不落库，无需设置密码");
        }
        User user = userMapper.findById(principal.getUserId());
        if (user == null) {
            throw new AuthException(401, "登录状态已失效，请重新登录");
        }
        boolean hasPw = user.getHasPassword() == null || user.getHasPassword() == 1;
        if (hasPw && (oldPassword == null || oldPassword.isBlank()
                || !passwordEncoder.matches(oldPassword, user.getPasswordHash()))) {
            log.warn("修改密码原密码校验失败 userId={}", user.getId());
            // 用 400 而非 401：前端把 401 统一处理为会话失效，改密失败不应清会话
            throw new AuthException(400, "原密码不正确");
        }
        validatePassword(user.getUsername(), newPassword);
        userMapper.updatePasswordById(user.getId(), passwordEncoder.encode(newPassword));
        log.info("{} userId={}", hasPw ? "修改密码" : "验证码注册账号补设密码", user.getId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("message", hasPw ? "密码已修改，下次登录请使用新密码" : "密码已设置，以后可用用户名或邮箱 + 密码登录");
        out.put("hasPassword", true);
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
        view.put("hasPassword", user.isHasPassword());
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
                .hasPassword(user.getHasPassword() == null || user.getHasPassword() == 1)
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
