package teach.aistar.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 阶段① 存量数据回填：把 owner_id 为空的历史记录归到管理员账号（可重复执行）。
 * <p>
 * 迁移脚本执行时管理员可能还没创建，所以应用启动创建管理员后再补一次回填。
 */
@Mapper
public interface OwnerBackfillMapper {

    @Update("update jb_resume set owner_id = #{ownerId} where owner_id is null")
    int backfillResume(@Param("ownerId") Integer ownerId);

    @Update("update jb_job_match set owner_id = #{ownerId} where owner_id is null")
    int backfillJobMatch(@Param("ownerId") Integer ownerId);

    @Update("update jb_interview set owner_id = #{ownerId} where owner_id is null")
    int backfillInterview(@Param("ownerId") Integer ownerId);

    @Update("update jb_weekly_report set owner_id = #{ownerId} where owner_id is null")
    int backfillWeeklyReport(@Param("ownerId") Integer ownerId);

    @Update("update jb_career_plan set owner_id = #{ownerId} where owner_id is null")
    int backfillCareerPlan(@Param("ownerId") Integer ownerId);

    @Update("update jb_jd_library set owner_id = #{ownerId} where owner_id is null")
    int backfillJdLibrary(@Param("ownerId") Integer ownerId);

    @Update("update jb_application set owner_id = #{ownerId} where owner_id is null")
    int backfillApplication(@Param("ownerId") Integer ownerId);

    @Update("update jb_skill_gap set owner_id = #{ownerId} where owner_id is null")
    int backfillSkillGap(@Param("ownerId") Integer ownerId);

    /** 汇总一次回填条数，便于启动日志核对 */
    default int backfillAll(Integer ownerId) {
        return backfillResume(ownerId) + backfillJobMatch(ownerId) + backfillInterview(ownerId)
                + backfillWeeklyReport(ownerId) + backfillCareerPlan(ownerId) + backfillJdLibrary(ownerId)
                + backfillApplication(ownerId) + backfillSkillGap(ownerId);
    }
}
