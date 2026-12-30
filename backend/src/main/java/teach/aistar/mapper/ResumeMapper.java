package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.model.Resume;

import java.util.List;

/**
 * 简历表 jb_resume 的数据访问
 * <p>
 * 与参考项目 demo 的 ResumeMapper 同风格：注解式 SQL，主键自增回填。
 */
@Mapper
public interface ResumeMapper {

    @Insert("insert into jb_resume(xingming, lianxi, youxiang, beijing, jingli, youshi, file_url) "
            + "values(#{xingming}, #{lianxi}, #{youxiang}, #{beijing}, #{jingli}, #{youshi}, #{fileUrl})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(Resume resume);

    @Select("select id, xingming, lianxi, youxiang, beijing, jingli, youshi, file_url, create_time "
            + "from jb_resume order by id desc")
    List<Resume> findAll();

    @Select("select id, xingming, lianxi, youxiang, beijing, jingli, youshi, file_url, create_time "
            + "from jb_resume where id = #{id}")
    Resume findById(@Param("id") Integer id);

    @Delete("delete from jb_resume where id = #{id}")
    int deleteById(@Param("id") Integer id);

    /** 在线编辑：只更新六个结构化字段，file_url 与 create_time 保持不变 */
    @Update("update jb_resume set xingming = #{xingming}, lianxi = #{lianxi}, youxiang = #{youxiang}, "
            + "beijing = #{beijing}, jingli = #{jingli}, youshi = #{youshi} where id = #{id}")
    int update(Resume resume);

    @Select("select count(*) from jb_resume")
    Integer count();
}
