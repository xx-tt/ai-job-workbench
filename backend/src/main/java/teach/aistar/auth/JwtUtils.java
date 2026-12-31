package teach.aistar.auth;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * 轻量 HS256 JWT 实现（只依赖 JDK 与项目已有的 fastjson2，不额外引入 JWT 库）。
 * <p>
 * 载荷字段：sub=账号标识（用户为 id，访客为 guestId）、uid、uname、role、oid(ownerId)、gid(guestId)、iat、exp。
 */
@Component
public class JwtUtils {

    private static final Logger log = LoggerFactory.getLogger(JwtUtils.class);
    private static final String DEFAULT_SECRET = "change-me-in-production-ai-job-workbench-2026";
    private static final String HEADER_SEGMENT = base64Url("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
    private static final String HMAC_ALG = "HmacSHA256";

    private final byte[] secret;
    private final long ttlSeconds;

    public JwtUtils(AuthProperties properties) {
        this.secret = properties.getJwtSecret().getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = properties.getTokenTtlHours() * 3600L;
        if (DEFAULT_SECRET.equals(properties.getJwtSecret())) {
            log.warn("当前使用默认 JWT 签名密钥，仅限本地演示；公网部署前请设置环境变量 JWT_SECRET");
        }
    }

    public long getTtlSeconds() {
        return ttlSeconds;
    }

    /** 签发：过期时间由服务端统一设定，不信任客户端传入 */
    public String issue(AuthUser user) {
        long now = System.currentTimeMillis() / 1000;
        long exp = now + ttlSeconds;
        JSONObject payload = new JSONObject();
        payload.put("sub", user.getGuestId() != null ? user.getGuestId() : String.valueOf(user.getUserId()));
        payload.put("uid", user.getUserId());
        payload.put("uname", user.getUsername());
        payload.put("role", user.getRole());
        payload.put("oid", user.getOwnerId());
        payload.put("gid", user.getGuestId());
        payload.put("iat", now);
        payload.put("exp", exp);
        String body = HEADER_SEGMENT + "." + base64Url(JSON.toJSONString(payload).getBytes(StandardCharsets.UTF_8));
        user.setExpiresAt(exp);
        return body + "." + sign(body);
    }

    /**
     * 校验并解析令牌；签名不符、结构不对、已过期都抛 IllegalArgumentException。
     */
    public AuthUser parse(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("缺少登录令牌");
        }
        String[] parts = token.trim().split("\\.");
        if (parts.length != 3) {
            throw new IllegalArgumentException("登录令牌格式不正确");
        }
        String body = parts[0] + "." + parts[1];
        String expected = sign(body);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("登录令牌签名校验失败");
        }
        JSONObject payload;
        try {
            payload = JSON.parseObject(new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalArgumentException("登录令牌内容无法解析");
        }
        if (payload == null) {
            throw new IllegalArgumentException("登录令牌内容为空");
        }
        long exp = payload.getLongValue("exp");
        if (exp <= System.currentTimeMillis() / 1000) {
            throw new IllegalArgumentException("登录已过期，请重新登录");
        }
        return AuthUser.builder()
                .userId(payload.getInteger("uid"))
                .username(payload.getString("uname"))
                .role(payload.getString("role"))
                .ownerId(payload.getInteger("oid"))
                .guestId(payload.getString("gid"))
                .expiresAt(exp)
                .build();
    }

    private String sign(String body) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(secret, HMAC_ALG));
            return base64Url(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("JWT 签名失败", e);
        }
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
