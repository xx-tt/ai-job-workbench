package teach.aistar.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import teach.aistar.model.PromptEvalRun;

import java.util.List;
import java.util.Map;

/**
 * Prompt 评测结果表 jb_prompt_eval_run
 */
@Mapper
public interface PromptEvalRunMapper {

    @Insert("insert into jb_prompt_eval_run(version_id, case_id, scene, passed, compliance_rate, "
            + "issues_json, raw_output, cost_ms) "
            + "values(#{versionId}, #{caseId}, #{scene}, #{passed}, #{complianceRate}, "
            + "#{issuesJson}, #{rawOutput}, #{costMs})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(PromptEvalRun run);

    @Select("select id, version_id, case_id, scene, passed, compliance_rate, issues_json, raw_output, "
            + "cost_ms, create_time from jb_prompt_eval_run order by id desc limit #{limit}")
    List<PromptEvalRun> findRecent(@Param("limit") int limit);

    @Select("select scene, count(*) as total, sum(passed) as passed, "
            + "round(avg(compliance_rate), 1) as avgCompliance from jb_prompt_eval_run group by scene")
    List<Map<String, Object>> statsByScene();

    @Select("select count(*) from jb_prompt_eval_run")
    Integer count();
}
