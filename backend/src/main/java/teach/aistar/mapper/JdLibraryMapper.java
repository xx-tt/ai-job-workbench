package teach.aistar.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import teach.aistar.auth.AuthContext;
import teach.aistar.model.JdTemplate;

import java.util.List;

/**
 * JD 库 jb_jd_library 的数据访问（按 owner_id 隔离）
 */
@Mapper
public interface JdLibraryMapper {

    @Insert("insert into jb_jd_library(title, company, tags, content, owner_id) "
            + "values(#{title}, #{company}, #{tags}, #{content}, #{ownerId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(JdTemplate template);

    default int save(JdTemplate template) {
        template.setOwnerId(AuthContext.ownerId());
        return insert(template);
    }

    @Update("update jb_jd_library set title = #{title}, company = #{company}, tags = #{tags}, "
            + "content = #{content} where id = #{id} and owner_id = #{ownerId}")
    int updateByOwner(JdTemplate template);

    default int update(JdTemplate template) {
        template.setOwnerId(AuthContext.ownerId());
        return updateByOwner(template);
    }

    @Select("select id, owner_id, title, company, tags, content, create_time, update_time "
            + "from jb_jd_library where owner_id = #{ownerId} order by update_time desc, id desc")
    List<JdTemplate> findAllByOwner(@Param("ownerId") Integer ownerId);

    default List<JdTemplate> findAll() {
        return findAllByOwner(AuthContext.ownerId());
    }

    @Select("select id, owner_id, title, company, tags, content, create_time, update_time "
            + "from jb_jd_library where id = #{id} and owner_id = #{ownerId}")
    JdTemplate findByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default JdTemplate findById(Integer id) {
        return findByIdAndOwner(id, AuthContext.ownerId());
    }

    @Delete("delete from jb_jd_library where id = #{id} and owner_id = #{ownerId}")
    int deleteByIdAndOwner(@Param("id") Integer id, @Param("ownerId") Integer ownerId);

    default int deleteById(Integer id) {
        return deleteByIdAndOwner(id, AuthContext.ownerId());
    }

    @Select("select count(*) from jb_jd_library where owner_id = #{ownerId}")
    Integer countByOwner(@Param("ownerId") Integer ownerId);

    default Integer count() {
        return countByOwner(AuthContext.ownerId());
    }
}
