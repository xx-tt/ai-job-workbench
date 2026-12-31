package teach.aistar.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 邮箱验证码 jb_email_code（只存 BCrypt 哈希，不存明文）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EmailCode implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer id;

    private String email;

    /** BCrypt 验证码哈希 */
    private String codeHash;

    /** 用途：login */
    private String purpose;

    /** 错误尝试次数 */
    private Integer attemptCount;

    /** 0=未使用 1=已使用/作废 */
    private Integer used;

    /** 发起发送的来源 IP */
    private String senderIp;

    private LocalDateTime expireTime;

    private LocalDateTime createTime;
}
