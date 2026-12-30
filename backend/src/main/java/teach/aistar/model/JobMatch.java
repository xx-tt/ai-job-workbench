package teach.aistar.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 岗位匹配记录，对应 jb_job_match 表
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class JobMatch implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;

    private Integer resumeId;

    private String resumeName;

    private String jdText;

    /** 匹配度 0-100 */
    private Integer score;

    /** 很高 / 较高 / 一般 / 偏低 */
    private String level;

    /** JSON 数组字符串 */
    private String hitPoints;

    /** JSON 数组字符串 */
    private String gapPoints;

    private String suggestion;

    private String rawJson;

    private LocalDateTime createTime;
}
