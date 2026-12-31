package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.auth.AuthContext;
import teach.aistar.model.JobMatch;

import java.util.List;

/**
 * 岗位匹配记录 jb_job_match 的数据访问（按 owner_id 隔离）
 */
@Mapper
public interface JobMatchMapper {

    @Insert("insert into jb_job_match(resume_id, resume_name, jd_text, score, level, "
            + "hit_points, gap_points, suggestion, raw_json, owner_id) "
            + "values(#{resumeId}, #{resumeName}, #{jdText}, #{score}, #{level}, "
            + "#{hitPoints}, #{gapPoints}, #{suggestion}, #{rawJson}, #{ownerId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(JobMatch match);

    default int save(JobMatch match) {
        match.setOwnerId(AuthContext.ownerId());
        return insert(match);
    }

    @Select("select id, owner_id, resume_id, resume_name, jd_text, score, level, hit_points, gap_points, "
            + "suggestion, raw_json, create_time from jb_job_match where owner_id = #{ownerId} order by id desc")
    List<JobMatch> findAllByOwner(@Param("ownerId") Integer ownerId);

    default List<JobMatch> findAll() {
        return findAllByOwner(AuthContext.ownerId());
    }

    @Select("select id, owner_id, resume_id, resume_name, jd_text, score, level, hit_points, gap_points, "
            + "suggestion, raw_json, create_time from jb_job_match where id = #{id} and owner_id = #{ownerId}")
    JobMatch findByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default JobMatch findById(Integer id) {
        return findByIdAndOwner(id, AuthContext.ownerId());
    }

    @Select("select count(*) from jb_job_match where owner_id = #{ownerId}")
    Integer countByOwner(@Param("ownerId") Integer ownerId);

    default Integer count() {
        return countByOwner(AuthContext.ownerId());
    }

    @Delete("delete from jb_job_match where id = #{id} and owner_id = #{ownerId}")
    int deleteByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default int deleteById(Integer id) {
        return deleteByIdAndOwner(id, AuthContext.ownerId());
    }

    /** 简历被删除后，把引用它的匹配记录解绑（resume_id 置空，名字仍保留） */
    @Update("update jb_job_match set resume_id = null where resume_id = #{resumeId} and owner_id = #{ownerId}")
    int clearResumeRefByOwner(@Param("resumeId") Integer resumeId, @Param("ownerId") Integer ownerId);

    default int clearResumeRef(Integer resumeId) {
        return clearResumeRefByOwner(resumeId, AuthContext.ownerId());
    }

    @Select("select round(avg(score), 0) from jb_job_match where score is not null and owner_id = #{ownerId}")
    Integer avgScoreByOwner(@Param("ownerId") Integer ownerId);

    default Integer avgScore() {
        return avgScoreByOwner(AuthContext.ownerId());
    }
}
