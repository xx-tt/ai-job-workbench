package teach.aistar.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.List;

/**
 * 跨域配置：默认只允许本机前端开发地址。
 * <p>
 * 原先 allowedOriginPatterns("*") + allowCredentials(true) 等于任意站点都能带凭证读接口，
 * 对一个存放简历手机号的服务是不可接受的；这里收敛为白名单，且前端不依赖 cookie，
 * 直接关掉 allowCredentials。端口用 * 通配，Vite 因 5173 被占用自动切到 5174/5175 时
 * 不会误判为非法来源；需要局域网预览时在 security.cors.allowed-origins 里追加来源。
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final List<String> allowedOrigins;

    public CorsConfig(@Value("${security.cors.allowed-origins:http://localhost:*,http://127.0.0.1:*}") String origins) {
        this.allowedOrigins = Arrays.stream(origins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns(allowedOrigins.toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(false)
                .maxAge(3600);
    }
}
