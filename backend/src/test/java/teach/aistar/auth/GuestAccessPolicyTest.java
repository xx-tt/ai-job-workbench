package teach.aistar.auth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 访问控制策略：公开接口、访客只读与 AI 体验白名单、/api 前缀归一化
 */
class GuestAccessPolicyTest {

    @Test
    void normalizeShouldStripApiPrefixAndTrailingSlash() {
        assertEquals("/match/run", GuestAccessPolicy.normalize("/api/match/run"));
        assertEquals("/match/run", GuestAccessPolicy.normalize("/match/run"));
        assertEquals("/match/run", GuestAccessPolicy.normalize("/api/match/run/"));
        assertEquals("/", GuestAccessPolicy.normalize("/api"));
        assertEquals("/", GuestAccessPolicy.normalize("/api/"));
        assertEquals("/", GuestAccessPolicy.normalize(null));
    }

    @Test
    void publicEndpointsShouldNotRequireToken() {
        assertTrue(GuestAccessPolicy.isPublic("/auth/login"));
        assertTrue(GuestAccessPolicy.isPublic("/auth/register"));
        assertTrue(GuestAccessPolicy.isPublic("/auth/demo"));
        assertFalse(GuestAccessPolicy.isPublic("/auth/me"));
        assertFalse(GuestAccessPolicy.isPublic("/resume/list"));
        assertTrue(GuestAccessPolicy.requiresAuth("/auth/me"));
    }

    @Test
    void guestCanReadAndRunAiEndpointsButNotMutate() {
        assertTrue(GuestAccessPolicy.isGuestAllowed("GET", "/resume/list", false));
        assertTrue(GuestAccessPolicy.isGuestAllowed("POST", "/match/run", false));
        assertTrue(GuestAccessPolicy.isGuestAllowed("POST", "/interview/generate", false));
        assertTrue(GuestAccessPolicy.isGuestAllowed("POST", "/career/run", false));
        assertTrue(GuestAccessPolicy.isGuestAllowed("POST", "/assistant/chat", false));
        assertTrue(GuestAccessPolicy.isGuestAllowed("POST", "/resume/upload", false));

        assertFalse(GuestAccessPolicy.isGuestAllowed("POST", "/resume/save", false));
        assertFalse(GuestAccessPolicy.isGuestAllowed("PUT", "/resume/1", false));
        assertFalse(GuestAccessPolicy.isGuestAllowed("DELETE", "/resume/1", false));
        assertFalse(GuestAccessPolicy.isGuestAllowed("POST", "/jd/save", false));
        assertFalse(GuestAccessPolicy.isGuestAllowed("POST", "/skill/toggle", false));
        assertFalse(GuestAccessPolicy.isGuestAllowed("POST", "/prompt-lab/eval", false));
    }

    @Test
    void guestUploadWithPreviewFalseShouldBeDenied() {
        assertFalse(GuestAccessPolicy.isGuestAllowed("POST", "/resume/upload", true));
        assertTrue(GuestAccessPolicy.isGuestAllowed("POST", "/resume/upload", false));
    }
}
