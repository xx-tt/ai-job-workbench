package teach.aistar.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.model.EmailCode;

import java.time.LocalDateTime;

/**
 * 邮箱验证码 jb_email_code 的数据访问
 */
@Mapper
public interface EmailCodeMapper {

    @Insert("insert into jb_email_code(email, code_hash, purpose, attempt_count, used, sender_ip, expire_time) "
            + "values(#{email}, #{codeHash}, #{purpose}, 0, 0, #{senderIp}, #{expireTime})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(EmailCode code);

    /** 该邮箱最近一条验证码记录（用于 60 秒重发冷却） */
    @Select("select id, email, code_hash, purpose, attempt_count, used, sender_ip, expire_time, create_time "
            + "from jb_email_code where email = #{email} order by id desc limit 1")
    EmailCode findLatestByEmail(@Param("email") String email);

    /** 该邮箱最新的未使用、未过期验证码 */
    @Select("select id, email, code_hash, purpose, attempt_count, used, sender_ip, expire_time, create_time "
            + "from jb_email_code where email = #{email} and used = 0 and expire_time > #{now} "
            + "order by id desc limit 1")
    EmailCode findActiveByEmail(@Param("email") String email, @Param("now") java.time.LocalDateTime now);

    /** 今日该邮箱已发送的验证码数（按自然日） */
    @Select("select count(*) from jb_email_code where email = #{email} and create_time >= #{startOfDay}")
    int countTodayByEmail(@Param("email") String email, @Param("startOfDay") LocalDateTime startOfDay);

    /** 今日该 IP 已发送的验证码数（按自然日） */
    @Select("select count(*) from jb_email_code where sender_ip = #{senderIp} and create_time >= #{startOfDay}")
    int countTodayByIp(@Param("senderIp") String senderIp, @Param("startOfDay") LocalDateTime startOfDay);

    @Update("update jb_email_code set used = 1 where id = #{id}")
    int markUsed(@Param("id") Integer id);

    @Update("update jb_email_code set attempt_count = attempt_count + 1 where id = #{id}")
    int incrementAttempts(@Param("id") Integer id);

    /** 错误次数达到上限后作废该邮箱所有未使用验证码 */
    @Update("update jb_email_code set used = 1 where email = #{email} and used = 0")
    int invalidateAllByEmail(@Param("email") String email);
}
