package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.auth.AuthContext;
import teach.aistar.model.Application;

import java.util.List;

/**
 * 投递追踪 jb_application 的数据访问（按 owner_id 隔离）
 */
@Mapper
public interface ApplicationMapper {

    @Insert("insert into jb_application(resume_id, resume_name, company, job_title, stage, channel, "
            + "salary, apply_date, note, owner_id) "
            + "values(#{resumeId}, #{resumeName}, #{company}, #{jobTitle}, #{stage}, #{channel}, "
            + "#{salary}, #{applyDate}, #{note}, #{ownerId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Application application);

    default int save(Application application) {
        application.setOwnerId(AuthContext.ownerId());
        return insert(application);
    }

    @Update("update jb_application set company = #{company}, job_title = #{jobTitle}, stage = #{stage}, "
            + "channel = #{channel}, salary = #{salary}, apply_date = #{applyDate}, note = #{note}, "
            + "resume_id = #{resumeId}, resume_name = #{resumeName} where id = #{id} and owner_id = #{ownerId}")
    int updateByOwner(Application application);

    default int update(Application application) {
        application.setOwnerId(AuthContext.ownerId());
        return updateByOwner(application);
    }

    /** 只改阶段（拖拽换列时用，避免整行重写） */
    @Update("update jb_application set stage = #{stage} where id = #{id} and owner_id = #{ownerId}")
    int updateStageByOwner(@Param("id") Integer id, @Param("stage") String stage, @Param("ownerId") Integer ownerId);

    default int updateStage(Integer id, String stage) {
        return updateStageByOwner(id, stage, AuthContext.ownerId());
    }

    @Select("select id, owner_id, resume_id, resume_name, company, job_title, stage, channel, salary, "
            + "apply_date, note, create_time, update_time from jb_application where owner_id = #{ownerId} "
            + "order by update_time desc, id desc")
    List<Application> findAllByOwner(@Param("ownerId") Integer ownerId);

    default List<Application> findAll() {
        return findAllByOwner(AuthContext.ownerId());
    }

    @Select("select id, owner_id, resume_id, resume_name, company, job_title, stage, channel, salary, "
            + "apply_date, note, create_time, update_time from jb_application where id = #{id} and owner_id = #{ownerId}")
    Application findByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default Application findById(Integer id) {
        return findByIdAndOwner(id, AuthContext.ownerId());
    }

    @Delete("delete from jb_application where id = #{id} and owner_id = #{ownerId}")
    int deleteByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default int deleteById(Integer id) {
        return deleteByIdAndOwner(id, AuthContext.ownerId());
    }

    @Select("select count(*) from jb_application where owner_id = #{ownerId}")
    Integer countByOwner(@Param("ownerId") Integer ownerId);

    default Integer count() {
        return countByOwner(AuthContext.ownerId());
    }

    @Select("select count(*) from jb_application where stage = #{stage} and owner_id = #{ownerId}")
    Integer countByStageAndOwner(@Param("stage") String stage, @Param("ownerId") Integer ownerId);

    default Integer countByStage(String stage) {
        return countByStageAndOwner(stage, AuthContext.ownerId());
    }

    /** 简历删除后解绑，保留姓名快照 */
    @Update("update jb_application set resume_id = null where resume_id = #{resumeId} and owner_id = #{ownerId}")
    int clearResumeRefByOwner(@Param("resumeId") Integer resumeId, @Param("ownerId") Integer ownerId);

    default int clearResumeRef(Integer resumeId) {
        return clearResumeRefByOwner(resumeId, AuthContext.ownerId());
    }
}
