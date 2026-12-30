package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import teach.aistar.model.WeeklyReport;

import java.util.List;

/**
 * AI 周报 jb_weekly_report 的数据访问
 */
@Mapper
public interface WeeklyReportMapper {

    @Insert("insert into jb_weekly_report(period, summary, highlights, todos, risk, stats_json) "
            + "values(#{period}, #{summary}, #{highlights}, #{todos}, #{risk}, #{statsJson})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(WeeklyReport report);

    @Select("select id, period, summary, highlights, todos, risk, stats_json, create_time "
            + "from jb_weekly_report order by id desc")
    List<WeeklyReport> findAll();

    @Select("select id, period, summary, highlights, todos, risk, stats_json, create_time "
            + "from jb_weekly_report order by id desc limit 1")
    WeeklyReport findLatest();

    @Delete("delete from jb_weekly_report where id = #{id}")
    int deleteById(@org.apache.ibatis.annotations.Param("id") Integer id);
}
