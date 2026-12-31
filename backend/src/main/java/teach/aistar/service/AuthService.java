package teach.aistar.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import teach.aistar.auth.AuthContext;
import teach.aistar.auth.AuthException;
import teach.aistar.auth.AuthUser;
import teach.aistar.auth.GuestQuotaService;
import teach.aistar.auth.JwtUtils;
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

    public AuthService(UserMapper userMapper, PasswordEncoder passwordEncoder,
                       JwtUtils jwtUtils, GuestQuotaService quotaService) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
        this.quotaService = quotaService;
    }

    @Transactional
    public Map<String, Object> register(String username, String password, String nickname) {
        String name = username == null ? "" : username.trim();
        if (!USERNAME_PATTERN.matcher(name).matches()) {
            throw new AuthException(400, "用户名需为 3-24 位字母、数字或下划线");
        }
        validatePassword(password);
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

    public Map<String, Object> login(String username, String password) {
        String name = username == null ? "" : username.trim();
        User user = name.isEmpty() ? null : userMapper.findByUsername(name);
        if (user == null) {
            throw new AuthException(401, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new AuthException(403, "账号已停用，请联系管理员");
        }
        if (password == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new AuthException(401, "用户名或密码错误");
        }
        return session(toAuthUser(user), "登录成功");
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

    private void validatePassword(String password) {
        if (password == null || password.length() < 6 || password.length() > 64) {
            throw new AuthException(400, "密码长度需为 6-64 位");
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
