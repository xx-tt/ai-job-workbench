package teach.aistar.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import teach.aistar.model.JobLink;

import java.util.List;

/**
 * 本地真实岗位链接库 jb_job_link 的数据访问
 */
@Mapper
public interface JobLinkMapper {

    @Select("select id, job_name, company, city, salary, url, tags, source, update_time "
            + "from jb_job_link order by id")
    List<JobLink> findAll();

    @Select("select count(*) from jb_job_link")
    Integer count();
}
