package teach.aistar.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * PII 屏蔽开关，对应 application.yml 中 pii.*
 * 默认值即「安全优先」：接口返回脱敏、外发给大模型的文本也脱敏，需要原文时显式按需揭示。
 */
@Data
@Component
@ConfigurationProperties(prefix = "pii")
public class PiiProperties {

    /** 接口返回（列表/详情/入库回执）是否默认脱敏 */
    private boolean enabled = true;

    /** 姓名是否也遮罩；默认 false，保证列表里还能区分多份简历 */
    private boolean maskName = false;

    /** 发往扣子工作流的 resume_text 等入参是否在出口处脱敏 */
    private boolean maskOutboundText = true;

    /** 是否允许按需揭示原文（关闭后 /resume/{id}/reveal 返回 403 语义的业务异常） */
    private boolean revealEnabled = true;
}
