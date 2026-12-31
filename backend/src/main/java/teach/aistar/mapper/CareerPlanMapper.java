package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.auth.AuthContext;
import teach.aistar.model.CareerPlan;

import java.util.List;

/**
 * AI 岗位推荐记录 jb_career_plan 的数据访问（按 owner_id 隔离）
 */
@Mapper
public interface CareerPlanMapper {

    @Insert("insert into jb_career_plan(resume_id, resume_name, jobs_json, outlook_json, salary_json, market_json, links_json, raw_json, owner_id) "
            + "values(#{resumeId}, #{resumeName}, #{jobsJson}, #{outlookJson}, #{salaryJson}, #{marketJson}, #{linksJson}, #{rawJson}, #{ownerId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(CareerPlan plan);

    default int save(CareerPlan plan) {
        plan.setOwnerId(AuthContext.ownerId());
        return insert(plan);
    }

    @Select("select id, owner_id, resume_id, resume_name, jobs_json, outlook_json, salary_json, market_json, links_json, raw_json, create_time "
            + "from jb_career_plan where owner_id = #{ownerId} order by id desc")
    List<CareerPlan> findAllByOwner(@Param("ownerId") Integer ownerId);

    default List<CareerPlan> findAll() {
        return findAllByOwner(AuthContext.ownerId());
    }

    @Select("select id, owner_id, resume_id, resume_name, jobs_json, outlook_json, salary_json, market_json, links_json, raw_json, create_time "
            + "from jb_career_plan where id = #{id} and owner_id = #{ownerId}")
    CareerPlan findByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default CareerPlan findById(Integer id) {
        return findByIdAndOwner(id, AuthContext.ownerId());
    }

    @Delete("delete from jb_career_plan where id = #{id} and owner_id = #{ownerId}")
    int deleteByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default int deleteById(Integer id) {
        return deleteByIdAndOwner(id, AuthContext.ownerId());
    }

    /** 只为补算出来的岗位链接回写 links_json */
    @Update("update jb_career_plan set links_json = #{linksJson} where id = #{id} and owner_id = #{ownerId}")
    int updateLinksByOwner(@Param("id") Integer id, @Param("linksJson") String linksJson, @Param("ownerId") Integer ownerId);

    default int updateLinks(Integer id, String linksJson) {
        return updateLinksByOwner(id, linksJson, AuthContext.ownerId());
    }

    /** 简历被删除后解绑 */
    @Update("update jb_career_plan set resume_id = null where resume_id = #{resumeId} and owner_id = #{ownerId}")
    int clearResumeRefByOwner(@Param("resumeId") Integer resumeId, @Param("ownerId") Integer ownerId);

    default int clearResumeRef(Integer resumeId) {
        return clearResumeRefByOwner(resumeId, AuthContext.ownerId());
    }

    @Select("select count(*) from jb_career_plan where owner_id = #{ownerId}")
    Integer countByOwner(@Param("ownerId") Integer ownerId);

    default Integer count() {
        return countByOwner(AuthContext.ownerId());
    }
}
