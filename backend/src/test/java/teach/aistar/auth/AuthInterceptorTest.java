package teach.aistar.auth;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import teach.aistar.mapper.UserMapper;
import teach.aistar.model.User;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 认证拦截器：免登录放行、401、每请求回库核验账号状态、访客写操作 403、AI 体验放行并扣配额、超过配额 429
 */
class AuthInterceptorTest {

    private JwtUtils jwtUtils;
    private GuestQuotaService quotaService;
    private UserMapper userMapper;
    private AuthInterceptor interceptor;

    @BeforeEach
    void setUp() {
        AuthProperties props = new AuthProperties();
        props.setJwtSecret("unit-test-secret-0123456789");
        props.setGuestDailyAiQuota(2);
        jwtUtils = new JwtUtils(props);
        quotaService = new GuestQuotaService(props);
        userMapper = mock(UserMapper.class);
        User active = new User();
        active.setId(5);
        active.setUsername("alice");
        active.setRole("user");
        active.setStatus(1);
        when(userMapper.findById(5)).thenReturn(active);
        interceptor = new AuthInterceptor(jwtUtils, quotaService, userMapper);
        AuthContext.clear();
    }

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    private MockHttpServletRequest request(String method, String uri) {
        MockHttpServletRequest req = new MockHttpServletRequest(method, uri);
        req.setRequestURI(uri);
        return req;
    }

    private String userToken() {
        return "Bearer " + jwtUtils.issue(AuthUser.builder()
                .userId(5).username("alice").role("user").ownerId(5).build());
    }

    private String guestToken() {
        return "Bearer " + jwtUtils.issue(AuthUser.builder()
                .username("访客体验").role("guest").ownerId(1).guestId("guest-1").build());
    }

    @Test
    void publicEndpointShouldPassWithoutToken() throws Exception {
        MockHttpServletRequest req = request("POST", "/api/auth/login");
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(req, res, new Object()));
    }

    @Test
    void missingOrInvalidTokenShouldReturn401() throws Exception {
        MockHttpServletRequest req = request("GET", "/api/resume/list");
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(req, res, new Object()));
        assertEquals(401, res.getStatus());

        MockHttpServletRequest bad = request("GET", "/api/resume/list");
        bad.addHeader("Authorization", "Bearer not.a.jwt");
        MockHttpServletResponse badRes = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(bad, badRes, new Object()));
        assertEquals(401, badRes.getStatus());
    }

    @Test
    void validTokenShouldPopulateAuthContext() throws Exception {
        MockHttpServletRequest req = request("GET", "/api/resume/list");
        req.addHeader("Authorization", userToken());
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(req, res, new Object()));
        assertNotNull(AuthContext.get());
        assertEquals(5, AuthContext.ownerId());
        interceptor.afterCompletion(req, res, new Object(), null);
        assertNull(AuthContext.get(), "请求结束后应清理 ThreadLocal");
    }

    @Test
    void disabledOrDeletedUserTokenShouldReturn401() throws Exception {
        // 账号被停用：旧令牌立即失效（每请求回库核验）
        User disabled = new User();
        disabled.setId(5);
        disabled.setUsername("alice");
        disabled.setStatus(0);
        when(userMapper.findById(5)).thenReturn(disabled);

        MockHttpServletRequest req = request("GET", "/api/resume/list");
        req.addHeader("Authorization", userToken());
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(req, res, new Object()));
        assertEquals(401, res.getStatus());
        assertNull(AuthContext.get());

        // 账号被删除：同样 401
        when(userMapper.findById(5)).thenReturn(null);
        MockHttpServletRequest req2 = request("GET", "/api/resume/list");
        req2.addHeader("Authorization", userToken());
        MockHttpServletResponse res2 = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(req2, res2, new Object()));
        assertEquals(401, res2.getStatus());
    }

    @Test
    void guestReadShouldPassButWriteShouldReturn403() throws Exception {
        MockHttpServletRequest read = request("GET", "/api/resume/list");
        read.addHeader("Authorization", guestToken());
        assertTrue(interceptor.preHandle(read, new MockHttpServletResponse(), new Object()));
        assertTrue(AuthContext.isGuest());

        MockHttpServletRequest write = request("DELETE", "/api/resume/1");
        write.addHeader("Authorization", guestToken());
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(write, res, new Object()));
        assertEquals(403, res.getStatus());
    }

    @Test
    void guestAiEndpointShouldConsumeQuotaThenReturn429() throws Exception {
        // 上限 2 次：前两次放行，第三次 429
        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = request("POST", "/api/match/run");
            req.addHeader("Authorization", guestToken());
            MockHttpServletResponse res = new MockHttpServletResponse();
            assertTrue(interceptor.preHandle(req, res, new Object()), "第 " + (i + 1) + " 次应放行");
            assertEquals(String.valueOf(1 - i), res.getHeader("X-Guest-Quota-Remaining"));
            interceptor.afterCompletion(req, res, new Object(), null);
        }
        MockHttpServletRequest third = request("POST", "/api/career/run");
        third.addHeader("Authorization", guestToken());
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(third, res, new Object()));
        assertEquals(429, res.getStatus());
    }

    @Test
    void guestUploadPreviewFalseShouldReturn403() throws Exception {
        MockHttpServletRequest req = request("POST", "/api/resume/upload");
        req.setParameter("preview", "false");
        req.addHeader("Authorization", guestToken());
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(req, res, new Object()));
        assertEquals(403, res.getStatus());
        assertEquals(2, quotaService.remaining("guest-1"), "被拒请求不应扣配额");
    }
}
