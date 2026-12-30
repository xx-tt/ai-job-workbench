package teach.aistar.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import teach.aistar.model.LlmCallLog;

import java.util.List;
import java.util.Map;

/**
 * LLM 调用审计表 jb_llm_call_log
 */
@Mapper
public interface LlmCallLogMapper {

    @Insert("insert into jb_llm_call_log(scene, provider, workflow_id, status, retry_count, error_code, "
            + "cost_ms, input_chars, output_chars, error_msg) "
            + "values(#{scene}, #{provider}, #{workflowId}, #{status}, #{retryCount}, #{errorCode}, "
            + "#{costMs}, #{inputChars}, #{outputChars}, #{errorMsg})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(LlmCallLog log);

    @Select("select id, scene, provider, workflow_id, status, retry_count, error_code, cost_ms, "
            + "input_chars, output_chars, error_msg, create_time from jb_llm_call_log order by id desc limit #{limit}")
    List<LlmCallLog> findRecent(@Param("limit") int limit);

    @Select("select scene, count(*) as total, "
            + "sum(case when status = 'success' then 1 else 0 end) as success, "
            + "round(avg(cost_ms), 0) as avgCostMs, max(cost_ms) as maxCostMs, "
            + "sum(retry_count) as retries from jb_llm_call_log group by scene")
    List<Map<String, Object>> statsByScene();

    @Select("select error_code as code, count(*) as count from jb_llm_call_log "
            + "where status = 'failed' and error_code is not null group by error_code order by count desc")
    List<Map<String, Object>> errorDistribution();

    @Select("select count(*) from jb_llm_call_log")
    Integer count();
}
