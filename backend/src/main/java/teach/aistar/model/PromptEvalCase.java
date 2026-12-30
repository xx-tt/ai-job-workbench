package teach.aistar.model;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Prompt 评测用例：输入变量、样例输出与期望断言
 */
@Data
public class PromptEvalCase implements Serializable {

    private Integer id;
    private String scene;
    private String name;
    private String caseType;
    private String inputJson;
    private String sampleOutput;
    private String expectedJson;
    private LocalDateTime createTime;
}
