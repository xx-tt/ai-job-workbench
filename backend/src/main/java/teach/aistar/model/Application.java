package teach.aistar.model;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 投递追踪 jb_application：一条投递一行，stage 对应看板列
 */
@Data
public class Application implements Serializable {

    private Integer id;

    /** 归属账号 id（数据隔离键，由 Mapper 默认方法从登录上下文写入） */
    private Integer ownerId;

    private Integer resumeId;

    private String resumeName;

    private String company;

    private String jobTitle;

    /** to_apply / applied / first / second / offer / rejected */
    private String stage;

    private String channel;

    private String salary;

    private LocalDate applyDate;

    private String note;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
