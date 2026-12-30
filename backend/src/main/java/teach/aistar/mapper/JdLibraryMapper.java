package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.model.JdTemplate;

import java.util.List;

/**
 * JD 库 jb_jd_library 的数据访问
 */
@Mapper
public interface JdLibraryMapper {

    @Insert("insert into jb_jd_library(title, company, tags, content) "
            + "values(#{title}, #{company}, #{tags}, #{content})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(JdTemplate template);

    @Update("update jb_jd_library set title = #{title}, company = #{company}, tags = #{tags}, "
            + "content = #{content} where id = #{id}")
    int update(JdTemplate template);

    @Select("select id, title, company, tags, content, create_time, update_time "
            + "from jb_jd_library order by update_time desc, id desc")
    List<JdTemplate> findAll();

    @Select("select id, title, company, tags, content, create_time, update_time "
            + "from jb_jd_library where id = #{id}")
    JdTemplate findById(@Param("id") Integer id);

    @Delete("delete from jb_jd_library where id = #{id}")
    int deleteById(@Param("id") Integer id);

    @Select("select count(*) from jb_jd_library")
    Integer count();
}
