package teach.aistar.model;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 技能缺口勾选状态 jb_skill_gap
 */
@Data
public class SkillGapMark implements Serializable {

    private Integer id;

    private String name;

    /** 0 = 待补齐，1 = 已补齐 */
    private Integer done;

    private LocalDateTime updateTime;
}
