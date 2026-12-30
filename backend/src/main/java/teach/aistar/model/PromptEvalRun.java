package teach.aistar.model;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 单次评测结果：通过与否、字段合规率、问题明细
 */
@Data
public class PromptEvalRun implements Serializable {

    private Integer id;
    private Integer versionId;
    private Integer caseId;
    private String scene;
    private Integer passed;
    private Integer complianceRate;
    private String issuesJson;
    private String rawOutput;
    private Integer costMs;
    private LocalDateTime createTime;
}
