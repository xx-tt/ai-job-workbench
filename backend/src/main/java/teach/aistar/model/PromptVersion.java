package teach.aistar.model;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Prompt 版本：记录某场景（W1~W5）的提示词模板与输出字段契约
 */
@Data
public class PromptVersion implements Serializable {

    private Integer id;
    private String scene;
    private String version;
    private String title;
    private String systemPrompt;
    private String constraintsJson;
    private String status;
    private LocalDateTime createTime;
}
