package teach.aistar.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.model.PromptVersion;

import java.util.List;

/**
 * Prompt 版本表 jb_prompt_version
 */
@Mapper
public interface PromptVersionMapper {

    @Insert("insert into jb_prompt_version(scene, version, title, system_prompt, constraints_json, status) "
            + "values(#{scene}, #{version}, #{title}, #{systemPrompt}, #{constraintsJson}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(PromptVersion version);

    @Select("select id, scene, version, title, system_prompt, constraints_json, status, create_time "
            + "from jb_prompt_version order by scene, id desc")
    List<PromptVersion> findAll();

    @Select("select id, scene, version, title, system_prompt, constraints_json, status, create_time "
            + "from jb_prompt_version where scene = #{scene} order by id desc")
    List<PromptVersion> findByScene(@Param("scene") String scene);

    @Select("select id, scene, version, title, system_prompt, constraints_json, status, create_time "
            + "from jb_prompt_version where id = #{id}")
    PromptVersion findById(@Param("id") Integer id);

    @Update("update jb_prompt_version set status = #{status} where id = #{id}")
    int updateStatus(@Param("id") Integer id, @Param("status") String status);

    @Select("select count(*) from jb_prompt_version")
    Integer count();
}
