package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.auth.AuthContext;
import teach.aistar.model.Interview;

import java.util.List;

/**
 * 模拟面试记录 jb_interview 的数据访问（按 owner_id 隔离）
 */
@Mapper
public interface InterviewMapper {

    @Insert("insert into jb_interview(resume_id, resume_name, jd_text, questions, answers, "
            + "total_score, feedback, status, owner_id) "
            + "values(#{resumeId}, #{resumeName}, #{jdText}, #{questions}, #{answers}, "
            + "#{totalScore}, #{feedback}, #{status}, #{ownerId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Interview interview);

    default int save(Interview interview) {
        interview.setOwnerId(AuthContext.ownerId());
        return insert(interview);
    }

    @Update("update jb_interview set answers = #{answers}, total_score = #{totalScore}, "
            + "feedback = #{feedback}, status = #{status} where id = #{id} and owner_id = #{ownerId}")
    int updateResultByOwner(Interview interview);

    default int updateResult(Interview interview) {
        interview.setOwnerId(AuthContext.ownerId());
        return updateResultByOwner(interview);
    }

    @Select("select id, owner_id, resume_id, resume_name, jd_text, questions, answers, total_score, "
            + "feedback, status, create_time from jb_interview where owner_id = #{ownerId} order by id desc")
    List<Interview> findAllByOwner(@Param("ownerId") Integer ownerId);

    default List<Interview> findAll() {
        return findAllByOwner(AuthContext.ownerId());
    }

    @Select("select id, owner_id, resume_id, resume_name, jd_text, questions, answers, total_score, "
            + "feedback, status, create_time from jb_interview where id = #{id} and owner_id = #{ownerId}")
    Interview findByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default Interview findById(Integer id) {
        return findByIdAndOwner(id, AuthContext.ownerId());
    }

    @Select("select count(*) from jb_interview where owner_id = #{ownerId}")
    Integer countByOwner(@Param("ownerId") Integer ownerId);

    default Integer count() {
        return countByOwner(AuthContext.ownerId());
    }

    @Delete("delete from jb_interview where id = #{id} and owner_id = #{ownerId}")
    int deleteByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default int deleteById(Integer id) {
        return deleteByIdAndOwner(id, AuthContext.ownerId());
    }

    /** 简历被删除后，把引用它的面试记录解绑（resume_id 置空，名字仍保留） */
    @Update("update jb_interview set resume_id = null where resume_id = #{resumeId} and owner_id = #{ownerId}")
    int clearResumeRefByOwner(@Param("resumeId") Integer resumeId, @Param("ownerId") Integer ownerId);

    default int clearResumeRef(Integer resumeId) {
        return clearResumeRefByOwner(resumeId, AuthContext.ownerId());
    }

    @Select("select round(avg(total_score), 0) from jb_interview where total_score is not null and owner_id = #{ownerId}")
    Integer avgScoreByOwner(@Param("ownerId") Integer ownerId);

    default Integer avgScore() {
        return avgScoreByOwner(AuthContext.ownerId());
    }
}
