package teach.aistar.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import teach.aistar.auth.AuthException;
import teach.aistar.auth.AuthProperties;
import teach.aistar.auth.AuthUser;
import teach.aistar.auth.EmailCodeService;
import teach.aistar.auth.GuestQuotaService;
import teach.aistar.auth.JwtUtils;
import teach.aistar.auth.LoginAttemptService;
import teach.aistar.mapper.UserMapper;
import teach.aistar.model.User;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 认证服务：注册校验 / 登录校验 / 一键体验令牌 / 配额
 */
class AuthServiceTest {

    private UserMapper userMapper;
    private PasswordEncoder encoder;
    private AuthProperties props;
    private JwtUtils jwtUtils;
    private GuestQuotaService quotaService;
    private LoginAttemptService loginAttemptService;
    private EmailCodeService emailCodeService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        encoder = new BCryptPasswordEncoder();
        props = new AuthProperties();
        props.setJwtSecret("unit-test-secret-0123456789");
        props.setGuestDailyAiQuota(3);
        jwtUtils = new JwtUtils(props);
        quotaService = new GuestQuotaService(props);
        loginAttemptService = new LoginAttemptService();
        emailCodeService = mock(EmailCodeService.class);
        authService = new AuthService(userMapper, encoder, jwtUtils, quotaService,
                loginAttemptService, emailCodeService);
    }

    @Test
    void registerShouldEncodePasswordAndReturnUserToken() {
        when(userMapper.findByUsername("alice")).thenReturn(null);
        when(userMapper.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10);
            return 1;
        });

        Map<String, Object> res = authService.register(" alice ", "secret123", "");

        String token = (String) res.get("token");
        assertNotNull(token);
        AuthUser parsed = jwtUtils.parse(token);
        assertEquals(10, parsed.getUserId());
        assertEquals("user", parsed.getRole());
        assertEquals(10, parsed.getOwnerId());

        org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userMapper).save(captor.capture());
        assertTrue(captor.getValue().getPasswordHash().startsWith("$2"), "密码应为 BCrypt 哈希");
        assertTrue(encoder.matches("secret123", captor.getValue().getPasswordHash()));
    }

    @Test
    void registerShouldRejectInvalidUsernameAndShortPassword() {
        AuthException badName = assertThrows(AuthException.class,
                () -> authService.register("ab", "secret123", null));
        assertEquals(400, badName.getStatus());
        assertTrue(badName.getMessage().contains("用户名"));

        AuthException badPwd = assertThrows(AuthException.class,
                () -> authService.register("alice", "12345", null));
        assertEquals(400, badPwd.getStatus());
        assertTrue(badPwd.getMessage().contains("密码"));
        verify(userMapper, never()).save(any());
    }

    @Test
    void registerShouldRejectDuplicateUsernameWith409() {
        when(userMapper.findByUsername("alice")).thenReturn(new User());
        AuthException e = assertThrows(AuthException.class,
                () -> authService.register("alice", "secret123", null));
        assertEquals(409, e.getStatus());
    }

    @Test
    void loginShouldVerifyPasswordAndRejectWrongOneWith401() {
        User stored = new User();
        stored.setId(2);
        stored.setUsername("bob");
        stored.setPasswordHash(encoder.encode("right-pass"));
        stored.setRole("user");
        stored.setStatus(1);
        when(userMapper.findByUsername("bob")).thenReturn(stored);

        AuthException wrong = assertThrows(AuthException.class,
                () -> authService.login("bob", "wrong-pass", "127.0.0.1"));
        assertEquals(401, wrong.getStatus());
        assertEquals("用户名或密码错误", wrong.getMessage());

        Map<String, Object> ok = authService.login("bob", "right-pass", "127.0.0.1");
        assertEquals("bob", jwtUtils.parse((String) ok.get("token")).getUsername());
    }

    @Test
    void loginShouldReturnSameGenericErrorForUnknownUser() {
        // 账号不存在：与「密码错误」同样的 401 文案，且失败计入节流（防用户名枚举）
        AuthException e = assertThrows(AuthException.class,
                () -> authService.login("nobody", "whatever1", "10.0.0.1"));
        assertEquals(401, e.getStatus());
        assertEquals("用户名或密码错误", e.getMessage());
        assertTrue(loginAttemptService.failureCount("nobody|10.0.0.1") == 1,
                "未知用户的失败也应计入登录节流");
    }

    @Test
    void loginShouldThrottleAfterRepeatedFailures() {
        User stored = new User();
        stored.setId(4);
        stored.setUsername("dave");
        stored.setPasswordHash(encoder.encode("right-pass"));
        stored.setRole("user");
        stored.setStatus(1);
        when(userMapper.findByUsername("dave")).thenReturn(stored);

        String key = "dave|192.168.1.1";
        for (int i = 0; i < LoginAttemptService.MAX_FAILURES; i++) {
            final String attempt = "bad" + i;
            assertThrows(AuthException.class, () -> authService.login("dave", attempt, "192.168.1.1"));
        }
        assertEquals(LoginAttemptService.MAX_FAILURES, loginAttemptService.failureCount(key));

        // 被锁定后即使密码正确也拒绝（429），成功登录则立即解锁
        AuthException blocked = assertThrows(AuthException.class,
                () -> authService.login("dave", "right-pass", "192.168.1.1"));
        assertEquals(429, blocked.getStatus());

        loginAttemptService.recordSuccess(key);
        Map<String, Object> ok = authService.login("dave", "right-pass", "192.168.1.1");
        assertEquals("dave", jwtUtils.parse((String) ok.get("token")).getUsername());
    }

    @Test
    void registerShouldRejectWeakPasswordPatterns() {
        when(userMapper.findByUsername(any())).thenReturn(null);

        AuthException onlyDigits = assertThrows(AuthException.class,
                () -> authService.register("alice", "12345678", null));
        assertTrue(onlyDigits.getMessage().contains("字母和数字"));

        AuthException onlyLetters = assertThrows(AuthException.class,
                () -> authService.register("alice", "abcdefgh", null));
        assertTrue(onlyLetters.getMessage().contains("字母和数字"));

        AuthException sameAsName = assertThrows(AuthException.class,
                () -> authService.register("alice123", "Alice123", null));
        assertTrue(sameAsName.getMessage().contains("用户名"));

        verify(userMapper, never()).save(any());
    }

    @Test
    void loginShouldRejectDisabledAccountWith403() {
        User stored = new User();
        stored.setId(3);
        stored.setUsername("carol");
        stored.setPasswordHash(encoder.encode("secret123"));
        stored.setRole("user");
        stored.setStatus(0);
        when(userMapper.findByUsername("carol")).thenReturn(stored);

        AuthException e = assertThrows(AuthException.class,
                () -> authService.login("carol", "secret123", "127.0.0.1"));
        assertEquals(403, e.getStatus());
    }

    @Test
    void demoShouldIssueGuestTokenPointingToDemoOwner() {
        when(userMapper.findFirstAdminId()).thenReturn(1);

        Map<String, Object> res = authService.demo();

        AuthUser guest = jwtUtils.parse((String) res.get("token"));
        assertTrue(guest.isGuest());
        assertEquals(1, guest.getOwnerId(), "访客数据归属应指向演示数据集（管理员）");
        assertNotNull(guest.getGuestId());
        @SuppressWarnings("unchecked")
        Map<String, Object> quota = (Map<String, Object>) res.get("guestQuota");
        assertEquals(3, quota.get("limit"));
        assertEquals(3, quota.get("remaining"));
    }

    @Test
    void demoShouldFailWhenNoAdminExists() {
        when(userMapper.findFirstAdminId()).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> authService.demo());
    }

    @Test
    void emailLoginShouldIssueTokenForExistingUser() {
        when(emailCodeService.verify(any(), any(), any())).thenReturn(true);
        User stored = new User();
        stored.setId(7);
        stored.setUsername("emma");
        stored.setEmail("emma@qq.com");
        stored.setRole("user");
        stored.setStatus(1);
        when(userMapper.findByEmail("emma@qq.com")).thenReturn(stored);

        Map<String, Object> res = authService.loginByEmail("Emma@QQ.com ", "123456", "1.1.1.1");
        AuthUser parsed = jwtUtils.parse((String) res.get("token"));
        assertEquals(7, parsed.getUserId());
        assertEquals("emma", parsed.getUsername());
        assertEquals(7, parsed.getOwnerId());
    }

    @Test
    void emailLoginShouldAutoRegisterNewEmail() {
        when(emailCodeService.verify(any(), any(), any())).thenReturn(true);
        when(userMapper.findByEmail("newbie@163.com")).thenReturn(null);
        when(userMapper.findByUsername("newbie")).thenReturn(null);
        when(userMapper.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(9);
            return 1;
        });

        Map<String, Object> res = authService.loginByEmail("newbie@163.com", "654321", "1.1.1.1");
        AuthUser parsed = jwtUtils.parse((String) res.get("token"));
        assertEquals(9, parsed.getUserId());
        assertEquals("user", parsed.getRole());

        org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userMapper).save(captor.capture());
        assertEquals("newbie@163.com", captor.getValue().getEmail());
        assertNotNull(captor.getValue().getPasswordHash(), "自动注册也应写入占位密码哈希（防空密码登录）");
    }

    @Test
    void emailLoginShouldPropagateVerifyFailureAndRejectDisabledAccount() {
        doThrow(new AuthException(401, "验证码错误"))
                .when(emailCodeService).verify(any(), any(), any());
        AuthException bad = assertThrows(AuthException.class,
                () -> authService.loginByEmail("x@qq.com", "000000", "1.1.1.1"));
        assertEquals(401, bad.getStatus());

        doReturn(true).when(emailCodeService).verify(any(), any(), any());
        User disabled = new User();
        disabled.setId(8);
        disabled.setUsername("gone");
        disabled.setStatus(0);
        when(userMapper.findByEmail("gone@qq.com")).thenReturn(disabled);
        AuthException stopped = assertThrows(AuthException.class,
                () -> authService.loginByEmail("gone@qq.com", "123456", "1.1.1.1"));
        assertEquals(403, stopped.getStatus());
    }
}
