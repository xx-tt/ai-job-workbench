package teach.aistar.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import teach.aistar.model.PromptEvalCase;

import java.util.List;

/**
 * Prompt 评测用例表 jb_prompt_eval_case
 */
@Mapper
public interface PromptEvalCaseMapper {

    @Insert("insert into jb_prompt_eval_case(scene, name, case_type, input_json, sample_output, expected_json) "
            + "values(#{scene}, #{name}, #{caseType}, #{inputJson}, #{sampleOutput}, #{expectedJson})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(PromptEvalCase evalCase);

    @Select("select id, scene, name, case_type, input_json, sample_output, expected_json, create_time "
            + "from jb_prompt_eval_case order by scene, id")
    List<PromptEvalCase> findAll();

    @Select("select id, scene, name, case_type, input_json, sample_output, expected_json, create_time "
            + "from jb_prompt_eval_case where scene = #{scene} order by id")
    List<PromptEvalCase> findByScene(@Param("scene") String scene);

    @Select("select id, scene, name, case_type, input_json, sample_output, expected_json, create_time "
            + "from jb_prompt_eval_case where id = #{id}")
    PromptEvalCase findById(@Param("id") Integer id);

    @Select("select count(*) from jb_prompt_eval_case")
    Integer count();
}
