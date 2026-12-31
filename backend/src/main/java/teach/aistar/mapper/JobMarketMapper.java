package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.auth.AuthContext;
import teach.aistar.model.JobMarket;

import java.util.List;

/**
 * 岗位薪资行情 jb_job_market 的数据访问（按 owner_id 隔离）：
 * 每个登录账号首次访问行情区时自动播种一份默认行情，之后的增删改只影响自己的数据
 */
@Mapper
public interface JobMarketMapper {

    @Insert("insert into jb_job_market(owner_id, job, city, salary, status, url) "
            + "values(#{ownerId}, #{job}, #{city}, #{salary}, #{status}, #{url})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(JobMarket row);

    default int save(JobMarket row) {
        row.setOwnerId(AuthContext.ownerId());
        return insert(row);
    }

    @Select("select id, owner_id, job, city, salary, status, url, create_time, update_time "
            + "from jb_job_market where owner_id = #{ownerId} order by id asc")
    List<JobMarket> findAllByOwner(@Param("ownerId") Integer ownerId);

    default List<JobMarket> findAll() {
        return findAllByOwner(AuthContext.ownerId());
    }

    @Select("select id, owner_id, job, city, salary, status, url, create_time, update_time "
            + "from jb_job_market where id = #{id} and owner_id = #{ownerId}")
    JobMarket findByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default JobMarket findById(Integer id) {
        return findByIdAndOwner(id, AuthContext.ownerId());
    }

    @Update("update jb_job_market set job = #{job}, city = #{city}, salary = #{salary}, "
            + "status = #{status}, url = #{url}, update_time = now() "
            + "where id = #{id} and owner_id = #{ownerId}")
    int updateByIdAndOwner(JobMarket row);

    default int update(JobMarket row) {
        row.setOwnerId(AuthContext.ownerId());
        return updateByIdAndOwner(row);
    }

    @Delete("delete from jb_job_market where id = #{id} and owner_id = #{ownerId}")
    int deleteByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default int deleteById(Integer id) {
        return deleteByIdAndOwner(id, AuthContext.ownerId());
    }

    @Select("select count(*) from jb_job_market where owner_id = #{ownerId}")
    Integer countByOwner(@Param("ownerId") Integer ownerId);
}
