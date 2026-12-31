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

    /** 归属账号 id（数据隔离键，由 Mapper 默认方法从登录上下文写入） */
    private Integer ownerId;

    private String name;

    /** 0 = 待补齐，1 = 已补齐 */
    private Integer done;

    private LocalDateTime updateTime;
}
