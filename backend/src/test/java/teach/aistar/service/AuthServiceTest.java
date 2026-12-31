package teach.aistar.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import teach.aistar.auth.AuthException;
import teach.aistar.auth.AuthProperties;
import teach.aistar.auth.AuthUser;
import teach.aistar.auth.GuestQuotaService;
import teach.aistar.auth.JwtUtils;
import teach.aistar.mapper.UserMapper;
import teach.aistar.model.User;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
        authService = new AuthService(userMapper, encoder, jwtUtils, quotaService);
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
                () -> authService.login("bob", "wrong-pass"));
        assertEquals(401, wrong.getStatus());
        assertEquals("用户名或密码错误", wrong.getMessage());

        Map<String, Object> ok = authService.login("bob", "right-pass");
        assertEquals("bob", jwtUtils.parse((String) ok.get("token")).getUsername());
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
                () -> authService.login("carol", "secret123"));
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
}
