package teach.aistar.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 近期岗位薪资行情（表 jb_job_market），W5 行情区的可编辑数据源
 */
@Data
public class JobMarket {

    private Integer id;

    /** 归属账号 id（数据隔离键，由 Mapper 默认方法从登录上下文写入） */
    private Integer ownerId;

    /** 岗位名称 */
    private String job;

    /** 城市 */
    private String city;

    /** 月薪区间，如 8-12K·13薪 */
    private String salary;

    /** 招聘状态，如 在招 */
    private String status;

    /** 岗位来源网址（可选，前端据此显示跳转按钮） */
    private String url;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
