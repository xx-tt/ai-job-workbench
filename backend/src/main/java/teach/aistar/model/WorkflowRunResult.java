package teach.aistar.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 扣子工作流执行结果封装（对应 SDK 的 RunWorkflowResp）
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class WorkflowRunResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 0 表示成功 */
    private Integer code;

    private String msg;

    /** 本次执行 id，排查问题用 */
    private String executeId;

    /** 结束节点输出，已把转义 JSON 解析成对象 */
    private Object data;

    /** 原始 data 字符串，前端「查看原始返回」用 */
    private String rawData;

    private Long cost;

    private String debugUrl;

    public boolean isSuccess() {
        return code == null || code == 0;
    }
}
