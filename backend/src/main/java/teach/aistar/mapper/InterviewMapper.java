package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.model.Interview;

import java.util.List;

/**
 * 模拟面试记录 jb_interview 的数据访问
 */
@Mapper
public interface InterviewMapper {

    @Insert("insert into jb_interview(resume_id, resume_name, jd_text, questions, answers, "
            + "total_score, feedback, status) "
            + "values(#{resumeId}, #{resumeName}, #{jdText}, #{questions}, #{answers}, "
            + "#{totalScore}, #{feedback}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(Interview interview);

    @Update("update jb_interview set answers = #{answers}, total_score = #{totalScore}, "
            + "feedback = #{feedback}, status = #{status} where id = #{id}")
    int updateResult(Interview interview);

    @Select("select id, resume_id, resume_name, jd_text, questions, answers, total_score, "
            + "feedback, status, create_time from jb_interview order by id desc")
    List<Interview> findAll();

    @Select("select id, resume_id, resume_name, jd_text, questions, answers, total_score, "
            + "feedback, status, create_time from jb_interview where id = #{id}")
    Interview findById(@Param("id") Integer id);

    @Select("select count(*) from jb_interview")
    Integer count();

    @Delete("delete from jb_interview where id = #{id}")
    int deleteById(@Param("id") Integer id);

    /** 简历被删除后，把引用它的面试记录解绑（resume_id 置空，名字仍保留） */
    @Update("update jb_interview set resume_id = null where resume_id = #{resumeId}")
    int clearResumeRef(@Param("resumeId") Integer resumeId);

    @Select("select round(avg(total_score), 0) from jb_interview where total_score is not null")
    Integer avgScore();
}
