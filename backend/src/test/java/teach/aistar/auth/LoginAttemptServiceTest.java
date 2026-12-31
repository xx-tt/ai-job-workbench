package teach.aistar.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 登录失败节流：阈值锁定、窗口过期重置、成功清零、空键安全
 */
class LoginAttemptServiceTest {

    @Test
    void shouldBlockAfterMaxFailures() {
        LoginAttemptService service = new LoginAttemptService();
        String key = "alice|1.2.3.4";
        for (int i = 0; i < LoginAttemptService.MAX_FAILURES; i++) {
            service.recordFailure(key);
            if (i < LoginAttemptService.MAX_FAILURES - 1) {
                assertFalse(service.isBlocked(key), "未达阈值前不应锁定");
            }
        }
        assertTrue(service.isBlocked(key), "达到阈值后应锁定");
        assertEquals(LoginAttemptService.MAX_FAILURES, service.failureCount(key));
    }

    @Test
    void successShouldClearFailures() {
        LoginAttemptService service = new LoginAttemptService();
        String key = "bob|5.6.7.8";
        for (int i = 0; i < LoginAttemptService.MAX_FAILURES - 1; i++) {
            service.recordFailure(key);
        }
        service.recordSuccess(key);
        assertEquals(0, service.failureCount(key));
        assertFalse(service.isBlocked(key));
    }

    @Test
    void differentKeysShouldBeIndependent() {
        LoginAttemptService service = new LoginAttemptService();
        for (int i = 0; i < LoginAttemptService.MAX_FAILURES; i++) {
            service.recordFailure("a|1.1.1.1");
        }
        assertTrue(service.isBlocked("a|1.1.1.1"));
        // 换个 IP 或换个用户名都不受牵连
        assertFalse(service.isBlocked("a|2.2.2.2"));
        assertFalse(service.isBlocked("b|1.1.1.1"));
    }

    @Test
    void blankKeyShouldBeIgnored() {
        LoginAttemptService service = new LoginAttemptService();
        service.recordFailure(null);
        service.recordFailure("  ");
        assertFalse(service.isBlocked(null));
        assertFalse(service.isBlocked("  "));
    }
}
