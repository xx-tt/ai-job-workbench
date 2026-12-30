package teach.aistar.config;

import com.coze.openapi.service.auth.TokenAuth;
import com.coze.openapi.service.service.CozeAPI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 构建全局唯一的 CozeAPI 客户端
 * <p>
 * 与参考项目 demo 的 CozeConfig 保持一致：TokenAuth 令牌认证 + 连接 30s / 读取 120s。
 * 工作流执行较慢，读取超时要留足（前端 axios 也放到 300s）。
 */
@Configuration
public class CozeConfig {

    private final CozeProperties properties;

    public CozeConfig(CozeProperties properties) {
        this.properties = properties;
    }

    @Bean
    public CozeAPI cozeAPI() {
        TokenAuth authCli = new TokenAuth(properties.getToken());
        return new CozeAPI.Builder()
                .baseURL(properties.getBaseUrl())
                .auth(authCli)
                .connectTimeout(30000)
                .readTimeout(120000)
                .build();
    }
}
