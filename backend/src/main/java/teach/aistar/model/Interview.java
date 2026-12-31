package teach.aistar.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 模拟面试记录，对应 jb_interview 表
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Interview implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;

    /** 归属账号 id（数据隔离键，由 Mapper 默认方法从登录上下文写入） */
    private Integer ownerId;

    private Integer resumeId;

    private String resumeName;

    private String jdText;

    /** 面试题 JSON 数组字符串：[{"q":"...","type":"技术"}] */
    private String questions;

    /** 作答记录 JSON 数组字符串：[{"q":"...","answer":"..."}] */
    private String answers;

    private Integer totalScore;

    /** 评分详情 JSON：{"comment":"...","dimensions":{...},"suggestion":"..."} */
    private String feedback;

    /** ongoing 进行中 / finished 已完成 */
    private String status;

    private LocalDateTime createTime;
}
