package teach.aistar.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import teach.aistar.mapper.EmailCodeMapper;
import teach.aistar.model.EmailCode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 邮箱验证码：格式与临时邮箱拦截、冷却、每日限额、错误尝试作废、哈希存储
 */
class EmailCodeServiceTest {

    private EmailCodeMapper mapper;
    private EmailSender sender;
    private PasswordEncoder encoder;
    private AuthProperties props;
    private LoginAttemptService throttle;
    private EmailCodeService service;

    @BeforeEach
    void setUp() {
        mapper = mock(EmailCodeMapper.class);
        sender = mock(EmailSender.class);
        encoder = new BCryptPasswordEncoder();
        props = new AuthProperties();
        throttle = new LoginAttemptService();
        service = new EmailCodeService(mapper, sender, encoder, props, throttle);
    }

    @Test
    void sendShouldRejectInvalidEmailAndDisposableDomain() {
        AuthException badFormat = assertThrows(AuthException.class,
                () -> service.send("not-an-email", "1.1.1.1"));
        assertEquals(400, badFormat.getStatus());

        AuthException disposable = assertThrows(AuthException.class,
                () -> service.send("a@10minutemail.com", "1.1.1.1"));
        assertTrue(disposable.getMessage().contains("临时邮箱"));
        verify(mapper, never()).save(any());
    }

    @Test
    void sendShouldEnforceCooldownAndDailyLimit() {
        EmailCode recent = new EmailCode();
        recent.setEmail("a@qq.com");
        recent.setCreateTime(java.time.LocalDateTime.now().minusSeconds(10));
        when(mapper.findLatestByEmail("a@qq.com")).thenReturn(recent);

        AuthException cooling = assertThrows(AuthException.class,
                () -> service.send("a@qq.com", "1.1.1.1"));
        assertEquals(429, cooling.getStatus());

        // 冷却已过，但今日已达上限
        recent.setCreateTime(java.time.LocalDateTime.now().minusMinutes(2));
        when(mapper.countTodayByEmail(org.mockito.ArgumentMatchers.eq("a@qq.com"), any()))
                .thenReturn(props.getEmailDailyLimitPerAddress());
        AuthException limited = assertThrows(AuthException.class,
                () -> service.send("a@qq.com", "1.1.1.1"));
        assertEquals(429, limited.getStatus());
    }

    @Test
    void sendShouldStoreHashAndDelegateToSender() {
        when(mapper.findLatestByEmail("b@qq.com")).thenReturn(null);
        when(mapper.countTodayByEmail(org.mockito.ArgumentMatchers.eq("b@qq.com"), any())).thenReturn(0);
        when(mapper.countTodayByIp(org.mockito.ArgumentMatchers.eq("1.1.1.1"), any())).thenReturn(0);

        service.send("B@QQ.com", "1.1.1.1");

        org.mockito.ArgumentCaptor<EmailCode> captor = org.mockito.ArgumentCaptor.forClass(EmailCode.class);
        verify(mapper).save(captor.capture());
        assertTrue(captor.getValue().getCodeHash().startsWith("$2"), "验证码应存 BCrypt 哈希");
        assertEquals("b@qq.com", captor.getValue().getEmail(), "邮箱应统一小写");
        verify(sender).sendVerificationCode(org.mockito.ArgumentMatchers.eq("b@qq.com"), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void verifyShouldInvalidateAfterMaxAttempts() {
        EmailCode active = new EmailCode();
        active.setId(1);
        active.setEmail("c@qq.com");
        active.setCodeHash(encoder.encode("123456"));
        active.setAttemptCount(0);
        active.setExpireTime(java.time.LocalDateTime.now().plusMinutes(5));
        when(mapper.findActiveByEmail(org.mockito.ArgumentMatchers.eq("c@qq.com"), any())).thenReturn(active);

        // 正确验证码：核销
        assertTrue(service.verify("c@qq.com", "123456", "1.1.1.1"));
        verify(mapper).markUsed(1);

        // 错 5 次后作废（mock 的 mapper 不会真正累加计数，预置 attemptCount=4 验证第 5 次触发）
        EmailCode another = new EmailCode();
        another.setId(2);
        another.setEmail("c@qq.com");
        another.setCodeHash(encoder.encode("654321"));
        another.setAttemptCount(EmailCodeService.MAX_ATTEMPTS - 1);
        another.setExpireTime(java.time.LocalDateTime.now().plusMinutes(5));
        when(mapper.findActiveByEmail(org.mockito.ArgumentMatchers.eq("c@qq.com"), any())).thenReturn(another);
        AuthException last = assertThrows(AuthException.class,
                () -> service.verify("c@qq.com", "000000", "1.1.1.1"));
        assertTrue(last.getMessage().contains("作废"));
        verify(mapper, atLeastOnce()).invalidateAllByEmail("c@qq.com");
    }

    @Test
    void verifyShouldRejectExpiredOrMissingCode() {
        when(mapper.findActiveByEmail(org.mockito.ArgumentMatchers.eq("d@qq.com"), any())).thenReturn(null);
        AuthException e = assertThrows(AuthException.class,
                () -> service.verify("d@qq.com", "123456", "1.1.1.1"));
        assertEquals(401, e.getStatus());
        assertTrue(e.getMessage().contains("无效或已过期"));
    }
}
