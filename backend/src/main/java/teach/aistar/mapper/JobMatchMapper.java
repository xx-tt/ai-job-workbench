package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.model.JobMatch;

import java.util.List;

/**
 * 岗位匹配记录 jb_job_match 的数据访问
 */
@Mapper
public interface JobMatchMapper {

    @Insert("insert into jb_job_match(resume_id, resume_name, jd_text, score, level, "
            + "hit_points, gap_points, suggestion, raw_json) "
            + "values(#{resumeId}, #{resumeName}, #{jdText}, #{score}, #{level}, "
            + "#{hitPoints}, #{gapPoints}, #{suggestion}, #{rawJson})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(JobMatch match);

    @Select("select id, resume_id, resume_name, jd_text, score, level, hit_points, gap_points, "
            + "suggestion, raw_json, create_time from jb_job_match order by id desc")
    List<JobMatch> findAll();

    @Select("select id, resume_id, resume_name, jd_text, score, level, hit_points, gap_points, "
            + "suggestion, raw_json, create_time from jb_job_match where id = #{id}")
    JobMatch findById(@Param("id") Integer id);

    @Select("select count(*) from jb_job_match")
    Integer count();

    @Delete("delete from jb_job_match where id = #{id}")
    int deleteById(@Param("id") Integer id);

    /** 简历被删除后，把引用它的匹配记录解绑（resume_id 置空，名字仍保留） */
    @Update("update jb_job_match set resume_id = null where resume_id = #{resumeId}")
    int clearResumeRef(@Param("resumeId") Integer resumeId);

    @Select("select round(avg(score), 0) from jb_job_match where score is not null")
    Integer avgScore();
}
