package teach.aistar.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 简历实体，对应 jb_resume 表
 * <p>
 * 字段名与「AI简历解析」工作流结束节点 output_list 里的 key 一一对应。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Resume implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;

    /** 归属账号 id（数据隔离键，由 Mapper 默认方法从登录上下文写入） */
    private Integer ownerId;

    /** 姓名，对应工作流 key: xingming */
    private String xingming;

    /** 联系方式，对应工作流 key: lianxi */
    private String lianxi;

    /** 邮箱，对应工作流 key: youxiang */
    private String youxiang;

    /** 教育背景，对应工作流 key: beijing */
    private String beijing;

    /** 工作经历，对应工作流 key: jingli */
    private String jingli;

    /** 个人优势，对应工作流 key: youshi */
    private String youshi;

    /** 七牛云 PDF 公网地址 */
    private String fileUrl;

    private LocalDateTime createTime;

    /** 把简历拼成一段文本，供岗位匹配 / 模拟面试工作流的 resume_text 入参使用 */
    public String toPlainText() {
        return "姓名：" + nvl(xingming)
                + "\n联系方式：" + nvl(lianxi)
                + "\n邮箱：" + nvl(youxiang)
                + "\n教育背景：" + nvl(beijing)
                + "\n工作经历：" + nvl(jingli)
                + "\n个人优势：" + nvl(youshi);
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }
}
