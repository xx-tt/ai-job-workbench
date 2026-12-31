package teach.aistar.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HS256 令牌：签发→解析往返、过期、篡改、密钥不一致
 */
class JwtUtilsTest {

    private AuthProperties props(int ttlHours, String secret) {
        AuthProperties p = new AuthProperties();
        p.setTokenTtlHours(ttlHours);
        p.setJwtSecret(secret);
        return p;
    }

    private AuthUser sampleUser() {
        return AuthUser.builder()
                .userId(7)
                .username("alice")
                .role("user")
                .ownerId(7)
                .build();
    }

    @Test
    void issueThenParseShouldKeepAllClaims() {
        JwtUtils jwt = new JwtUtils(props(24, "unit-test-secret-0123456789"));
        String token = jwt.issue(sampleUser());

        assertEquals(3, token.split("\\.").length, "JWT 应为 header.payload.signature 三段");
        AuthUser parsed = jwt.parse(token);
        assertEquals(7, parsed.getUserId());
        assertEquals("alice", parsed.getUsername());
        assertEquals("user", parsed.getRole());
        assertEquals(7, parsed.getOwnerId());
        assertEquals(null, parsed.getGuestId());
        assertNotNull(parsed.getExpiresAt());
        assertTrue(parsed.getExpiresAt() > System.currentTimeMillis() / 1000);
    }

    @Test
    void guestTokenShouldCarryGuestIdAndDemoOwner() {
        JwtUtils jwt = new JwtUtils(props(24, "unit-test-secret-0123456789"));
        AuthUser guest = AuthUser.builder()
                .username("访客体验").role("guest").ownerId(1).guestId("g-123").build();
        String token = jwt.issue(guest);

        AuthUser parsed = jwt.parse(token);
        assertTrue(parsed.isGuest());
        assertEquals("g-123", parsed.getGuestId());
        assertEquals(1, parsed.getOwnerId());
    }

    @Test
    void expiredTokenShouldBeRejected() {
        JwtUtils jwt = new JwtUtils(props(0, "unit-test-secret-0123456789"));
        String token = jwt.issue(sampleUser());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> jwt.parse(token));
        assertTrue(e.getMessage().contains("过期"));
    }

    @Test
    void tamperedPayloadShouldBeRejected() {
        JwtUtils jwt = new JwtUtils(props(24, "unit-test-secret-0123456789"));
        String token = jwt.issue(sampleUser());
        String[] parts = token.split("\\.");
        // 换掉载荷但保留原签名
        String forged = parts[0] + "." + java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"uid\":1,\"role\":\"admin\"}".getBytes()) + "." + parts[2];
        assertThrows(IllegalArgumentException.class, () -> jwt.parse(forged));
    }

    @Test
    void tokenSignedByAnotherSecretShouldBeRejected() {
        String token = new JwtUtils(props(24, "secret-A-0123456789")).issue(sampleUser());
        JwtUtils other = new JwtUtils(props(24, "secret-B-0123456789"));
        assertThrows(IllegalArgumentException.class, () -> other.parse(token));
    }

    @Test
    void malformedTokensShouldBeRejected() {
        JwtUtils jwt = new JwtUtils(props(24, "unit-test-secret-0123456789"));
        assertThrows(IllegalArgumentException.class, () -> jwt.parse(null));
        assertThrows(IllegalArgumentException.class, () -> jwt.parse("   "));
        assertThrows(IllegalArgumentException.class, () -> jwt.parse("abc.def"));
    }
}
