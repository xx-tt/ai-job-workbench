package teach.aistar.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 扣子工作流相关配置，对应 application.yml 中 coze.api.*
 */
@Data
@Component
@ConfigurationProperties(prefix = "coze.api")
public class CozeProperties {

    /** 扣子开放平台地址 */
    private String baseUrl;

    /** 个人访问令牌 PAT */
    private String token;

    /** W1 简历解析工作流 ID */
    private String workFlowResumeId;

    /** W2 岗位匹配工作流 ID */
    private String workFlowMatchId;

    /** W3 模拟面试工作流 ID */
    private String workFlowInterviewId;

    /** W4 求职周报工作流 ID */
    private String workFlowReportId;

    /** W5 岗位推荐与预测工作流 ID */
    private String workFlowCareerId;

    /** 站内 AI 助手智能体 ID（扣子智能体发布为 API 渠道后获得） */
    private String botId;

    /** 调用智能体时使用的终端用户标识，固定一个即可 */
    private String userId = "u_job_workbench";

    /** 智能体对话轮询的间隔（毫秒）与最大等待次数 */
    private long botPollInterval = 900L;
    private int botPollMaxTimes = 40;
}
