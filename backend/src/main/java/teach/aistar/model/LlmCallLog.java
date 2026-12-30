package teach.aistar.model;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * LLM 调用审计：记录每次扣子工作流/智能体调用的成本与结果
 */
@Data
public class LlmCallLog implements Serializable {

    private Integer id;
    private String scene;
    private String provider;
    private String workflowId;
    private String status;
    private Integer retryCount;
    private String errorCode;
    private Integer costMs;
    private Integer inputChars;
    private Integer outputChars;
    private String errorMsg;
    private LocalDateTime createTime;
}
