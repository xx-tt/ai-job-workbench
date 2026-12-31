package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import teach.aistar.auth.AuthContext;
import teach.aistar.model.WeeklyReport;

import java.util.List;

/**
 * AI 周报 jb_weekly_report 的数据访问（按 owner_id 隔离）
 */
@Mapper
public interface WeeklyReportMapper {

    @Insert("insert into jb_weekly_report(period, summary, highlights, todos, risk, stats_json, owner_id) "
            + "values(#{period}, #{summary}, #{highlights}, #{todos}, #{risk}, #{statsJson}, #{ownerId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(WeeklyReport report);

    default int save(WeeklyReport report) {
        report.setOwnerId(AuthContext.ownerId());
        return insert(report);
    }

    @Select("select id, owner_id, period, summary, highlights, todos, risk, stats_json, create_time "
            + "from jb_weekly_report where owner_id = #{ownerId} order by id desc")
    List<WeeklyReport> findAllByOwner(@Param("ownerId") Integer ownerId);

    default List<WeeklyReport> findAll() {
        return findAllByOwner(AuthContext.ownerId());
    }

    @Select("select id, owner_id, period, summary, highlights, todos, risk, stats_json, create_time "
            + "from jb_weekly_report where owner_id = #{ownerId} order by id desc limit 1")
    WeeklyReport findLatestByOwner(@Param("ownerId") Integer ownerId);

    default WeeklyReport findLatest() {
        return findLatestByOwner(AuthContext.ownerId());
    }

    @Delete("delete from jb_weekly_report where id = #{id} and owner_id = #{ownerId}")
    int deleteByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default int deleteById(Integer id) {
        return deleteByIdAndOwner(id, AuthContext.ownerId());
    }
}
