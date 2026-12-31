package teach.aistar.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 访客每日 AI 体验配额：按会话独立计数，扣完拒绝，重置后恢复
 */
class GuestQuotaServiceTest {

    private GuestQuotaService service(int limit) {
        AuthProperties props = new AuthProperties();
        props.setGuestDailyAiQuota(limit);
        return new GuestQuotaService(props);
    }

    @Test
    void shouldAllowConfiguredAttemptsThenReject() {
        GuestQuotaService quota = service(3);
        assertEquals(3, quota.remaining("guest-a"));

        assertTrue(quota.tryConsume("guest-a"));
        assertTrue(quota.tryConsume("guest-a"));
        assertTrue(quota.tryConsume("guest-a"));
        assertFalse(quota.tryConsume("guest-a"), "第 4 次应被拒绝");
        assertEquals(0, quota.remaining("guest-a"));
    }

    @Test
    void differentGuestSessionsShouldNotShareQuota() {
        GuestQuotaService quota = service(2);
        assertTrue(quota.tryConsume("guest-a"));
        assertTrue(quota.tryConsume("guest-a"));
        assertFalse(quota.tryConsume("guest-a"));
        // 另一个人一键体验拿到新会话，配额独立
        assertEquals(2, quota.remaining("guest-b"));
        assertTrue(quota.tryConsume("guest-b"));
    }

    @Test
    void zeroLimitShouldAlwaysRejectAndBlankGuestShouldReject() {
        GuestQuotaService zero = service(0);
        assertFalse(zero.tryConsume("guest-a"));
        GuestQuotaService quota = service(3);
        assertFalse(quota.tryConsume(null));
        assertFalse(quota.tryConsume(" "));
        assertEquals(0, quota.remaining(null));
    }

    @Test
    void resetAllShouldRestoreQuota() {
        GuestQuotaService quota = service(1);
        assertTrue(quota.tryConsume("guest-a"));
        assertFalse(quota.tryConsume("guest-a"));
        quota.resetAll();
        assertTrue(quota.tryConsume("guest-a"));
    }
}
