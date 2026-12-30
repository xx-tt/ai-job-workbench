package teach.aistar.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 本地真实岗位链接库（表 jb_job_link）
 * 用途：搜索插件不可用（额度耗尽 / 返回无链接）时，按推荐岗位名做兜底匹配
 */
@Data
public class JobLink {

    private Integer id;

    /** 岗位名称 */
    private String jobName;

    /** 公司名称 */
    private String company;

    /** 城市 */
    private String city;

    /** 薪资区间 */
    private String salary;

    /** 岗位详情页链接 */
    private String url;

    /** 关键词（逗号分隔），用于匹配 */
    private String tags;

    /** 来源站点 */
    private String source;

    private LocalDateTime updateTime;
}
