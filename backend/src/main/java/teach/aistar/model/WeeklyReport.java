package teach.aistar.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI 求职周报，对应 jb_weekly_report 表
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class WeeklyReport implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;

    /** 归属账号 id（数据隔离键，由 Mapper 默认方法从登录上下文写入） */
    private Integer ownerId;

    /** 周期，如 2026-11-10 ~ 2026-11-16 */
    private String period;

    private String summary;

    /** JSON 数组字符串 */
    private String highlights;

    /** JSON 数组字符串 */
    private String todos;

    private String risk;

    private String statsJson;

    private LocalDateTime createTime;
}
