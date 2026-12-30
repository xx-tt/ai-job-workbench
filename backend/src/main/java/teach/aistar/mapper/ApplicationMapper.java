package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.model.Application;

import java.util.List;

/**
 * 投递追踪 jb_application 的数据访问
 */
@Mapper
public interface ApplicationMapper {

    @Insert("insert into jb_application(resume_id, resume_name, company, job_title, stage, channel, "
            + "salary, apply_date, note) "
            + "values(#{resumeId}, #{resumeName}, #{company}, #{jobTitle}, #{stage}, #{channel}, "
            + "#{salary}, #{applyDate}, #{note})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(Application application);

    @Update("update jb_application set company = #{company}, job_title = #{jobTitle}, stage = #{stage}, "
            + "channel = #{channel}, salary = #{salary}, apply_date = #{applyDate}, note = #{note}, "
            + "resume_id = #{resumeId}, resume_name = #{resumeName} where id = #{id}")
    int update(Application application);

    /** 只改阶段（拖拽换列时用，避免整行重写） */
    @Update("update jb_application set stage = #{stage} where id = #{id}")
    int updateStage(@Param("id") Integer id, @Param("stage") String stage);

    @Select("select id, resume_id, resume_name, company, job_title, stage, channel, salary, "
            + "apply_date, note, create_time, update_time from jb_application "
            + "order by update_time desc, id desc")
    List<Application> findAll();

    @Select("select id, resume_id, resume_name, company, job_title, stage, channel, salary, "
            + "apply_date, note, create_time, update_time from jb_application where id = #{id}")
    Application findById(@Param("id") Integer id);

    @Delete("delete from jb_application where id = #{id}")
    int deleteById(@Param("id") Integer id);

    @Select("select count(*) from jb_application")
    Integer count();

    @Select("select count(*) from jb_application where stage = #{stage}")
    Integer countByStage(@Param("stage") String stage);

    /** 简历删除后解绑，保留姓名快照 */
    @Update("update jb_application set resume_id = null where resume_id = #{resumeId}")
    int clearResumeRef(@Param("resumeId") Integer resumeId);
}
