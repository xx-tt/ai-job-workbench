package teach.aistar.model;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * JD 库模板 jb_jd_library：常用岗位 JD，供岗位匹配 / 模拟面试直接复用
 */
@Data
public class JdTemplate implements Serializable {

    private Integer id;

    /** 归属账号 id（数据隔离键，由 Mapper 默认方法从登录上下文写入） */
    private Integer ownerId;

    /** 岗位名称 */
    private String title;

    /** 公司（可空） */
    private String company;

    /** 标签，逗号分隔 */
    private String tags;

    /** JD 正文 */
    private String content;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
