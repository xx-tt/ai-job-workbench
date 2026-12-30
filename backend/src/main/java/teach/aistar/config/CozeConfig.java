package teach.aistar.config;

import com.coze.openapi.service.auth.TokenAuth;
import com.coze.openapi.service.service.CozeAPI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import teach.aistar.util.CozeApiClient;

/**
 * 扣子客户端配置：
 * - CozeApiClient：主用的 REST 直连客户端，兼容新版 app_id / workflow_version / connector_id 参数
 * - CozeAPI：保留官方 SDK Bean，便于历史代码与对照参考
 */
@Configuration
public class CozeConfig {

    private final CozeProperties properties;

    public CozeConfig(CozeProperties properties) {
        this.properties = properties;
    }

    @Bean
    public CozeApiClient cozeApiClient() {
        return new CozeApiClient(properties.getBaseUrl(), properties.getToken());
    }

    @Bean
    public CozeAPI cozeAPI() {
        TokenAuth authCli = new TokenAuth(properties.getToken());
        return new CozeAPI.Builder()
                .baseURL(properties.getBaseUrl())
                .auth(authCli)
                .connectTimeout(30000)
                .readTimeout(95000)
                .build();
    }
}
