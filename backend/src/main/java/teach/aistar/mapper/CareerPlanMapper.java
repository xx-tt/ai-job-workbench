package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.model.CareerPlan;

import java.util.List;

/**
 * AI 岗位推荐记录 jb_career_plan 的数据访问
 */
@Mapper
public interface CareerPlanMapper {

    @Insert("insert into jb_career_plan(resume_id, resume_name, jobs_json, outlook_json, salary_json, market_json, links_json, raw_json) "
            + "values(#{resumeId}, #{resumeName}, #{jobsJson}, #{outlookJson}, #{salaryJson}, #{marketJson}, #{linksJson}, #{rawJson})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(CareerPlan plan);

    @Select("select id, resume_id, resume_name, jobs_json, outlook_json, salary_json, market_json, links_json, raw_json, create_time "
            + "from jb_career_plan order by id desc")
    List<CareerPlan> findAll();

    @Select("select id, resume_id, resume_name, jobs_json, outlook_json, salary_json, market_json, links_json, raw_json, create_time "
            + "from jb_career_plan where id = #{id}")
    CareerPlan findById(@Param("id") Integer id);

    @Delete("delete from jb_career_plan where id = #{id}")
    int deleteById(@Param("id") Integer id);

    /** 只为补算出来的岗位链接回写 links_json */
    @Update("update jb_career_plan set links_json = #{linksJson} where id = #{id}")
    int updateLinks(@Param("id") Integer id, @Param("linksJson") String linksJson);

    /** 简历被删除后解绑 */
    @Update("update jb_career_plan set resume_id = null where resume_id = #{resumeId}")
    int clearResumeRef(@Param("resumeId") Integer resumeId);

    @Select("select count(*) from jb_career_plan")
    Integer count();
}
