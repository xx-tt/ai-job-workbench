package teach.aistar.model;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 岗位推荐与预测结果（表 jb_career_plan）
 */
@Data
public class CareerPlan {

    private Integer id;

    /** 归属账号 id（数据隔离键，由 Mapper 默认方法从登录上下文写入） */
    private Integer ownerId;

    /** 简历 ID */
    private Integer resumeId;

    /** 简历姓名 */
    private String resumeName;

    /** 推荐岗位列表，JSON 数组字符串 */
    private String jobsJson;

    /** 就业预测，JSON 对象字符串 */
    private String outlookJson;

    /** 薪资预测，JSON 对象字符串 */
    private String salaryJson;

    /** 近期就业形势（联网搜索结果），JSON 对象字符串 */
    private String marketJson;

    /** 真实岗位链接（搜索节点返回的 job_links），JSON 数组字符串 */
    private String linksJson;

    /** 工作流原始返回 */
    private String rawJson;

    private LocalDateTime createTime;
}
