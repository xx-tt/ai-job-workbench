package teach.aistar.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.model.User;

/**
 * 账号表 jb_user 的数据访问
 */
@Mapper
public interface UserMapper {

    @Insert("insert into jb_user(username, password_hash, nickname, email, role, status, has_password) "
            + "values(#{username}, #{passwordHash}, #{nickname}, #{email}, #{role}, #{status}, #{hasPassword})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(User user);

    @Select("select id, username, password_hash, nickname, email, role, status, has_password, create_time "
            + "from jb_user where username = #{username} limit 1")
    User findByUsername(@Param("username") String username);

    @Select("select id, username, password_hash, nickname, email, role, status, has_password, create_time "
            + "from jb_user where email = #{email} limit 1")
    User findByEmail(@Param("email") String email);

    @Select("select id, username, password_hash, nickname, email, role, status, has_password, create_time "
            + "from jb_user where id = #{id}")
    User findById(@Param("id") Integer id);

    /** 补设 / 修改登录密码：写入真实 BCrypt 哈希并标记 has_password=1 */
    @Update("update jb_user set password_hash = #{passwordHash}, has_password = 1 where id = #{id}")
    int updatePasswordById(@Param("id") Integer id, @Param("passwordHash") String passwordHash);

    @Select("select count(*) from jb_user")
    int count();

    /** 演示数据集的归属账号：第一个管理员 */
    @Select("select id from jb_user where role = 'admin' order by id limit 1")
    Integer findFirstAdminId();
}
