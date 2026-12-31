package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.auth.AuthContext;
import teach.aistar.model.Resume;

import java.util.List;

/**
 * 简历表 jb_resume 的数据访问
 * <p>
 * 阶段①起所有读写都按 owner_id 隔离：对外保留原方法名（默认方法从 AuthContext 取归属账号），
 * 真正带 SQL 的是 *ByOwner 原始方法，避免任何调用点忘了传归属参数。
 */
@Mapper
public interface ResumeMapper {

    @Insert("insert into jb_resume(xingming, lianxi, youxiang, beijing, jingli, youshi, file_url, owner_id) "
            + "values(#{xingming}, #{lianxi}, #{youxiang}, #{beijing}, #{jingli}, #{youshi}, #{fileUrl}, #{ownerId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Resume resume);

    default int save(Resume resume) {
        resume.setOwnerId(AuthContext.ownerId());
        return insert(resume);
    }

    @Select("select id, owner_id, xingming, lianxi, youxiang, beijing, jingli, youshi, file_url, create_time "
            + "from jb_resume where owner_id = #{ownerId} order by id desc")
    List<Resume> findAllByOwner(@Param("ownerId") Integer ownerId);

    default List<Resume> findAll() {
        return findAllByOwner(AuthContext.ownerId());
    }

    @Select("select id, owner_id, xingming, lianxi, youxiang, beijing, jingli, youshi, file_url, create_time "
            + "from jb_resume where id = #{id} and owner_id = #{ownerId}")
    Resume findByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default Resume findById(Integer id) {
        return findByIdAndOwner(id, AuthContext.ownerId());
    }

    @Delete("delete from jb_resume where id = #{id} and owner_id = #{ownerId}")
    int deleteByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default int deleteById(Integer id) {
        return deleteByIdAndOwner(id, AuthContext.ownerId());
    }

    /** 在线编辑：只更新六个结构化字段，file_url 与 create_time 保持不变 */
    @Update("update jb_resume set xingming = #{xingming}, lianxi = #{lianxi}, youxiang = #{youxiang}, "
            + "beijing = #{beijing}, jingli = #{jingli}, youshi = #{youshi} "
            + "where id = #{id} and owner_id = #{ownerId}")
    int updateByOwner(Resume resume);

    default int update(Resume resume) {
        resume.setOwnerId(AuthContext.ownerId());
        return updateByOwner(resume);
    }

    @Select("select count(*) from jb_resume where owner_id = #{ownerId}")
    Integer countByOwner(@Param("ownerId") Integer ownerId);

    default Integer count() {
        return countByOwner(AuthContext.ownerId());
    }
}
