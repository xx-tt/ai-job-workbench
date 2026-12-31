package teach.aistar.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import teach.aistar.auth.AuthContext;
import teach.aistar.model.SkillGapMark;

import java.util.List;

/**
 * 技能缺口「已补」标记 jb_skill_gap（按 owner_id 隔离，唯一键 owner_id + name）
 */
@Mapper
public interface SkillGapMapper {

    @Select("select id, owner_id, name, done, update_time from jb_skill_gap where owner_id = #{ownerId}")
    List<SkillGapMark> findAllByOwner(@Param("ownerId") Integer ownerId);

    default List<SkillGapMark> findAll() {
        return findAllByOwner(AuthContext.ownerId());
    }

    @Select("select id, owner_id, name, done, update_time from jb_skill_gap where name = #{name} and owner_id = #{ownerId}")
    SkillGapMark findByNameAndOwner(@Param("name") String name, @Param("ownerId") Integer ownerId);

    default SkillGapMark findByName(String name) {
        return findByNameAndOwner(name, AuthContext.ownerId());
    }

    /** 有则更新勾选状态，无则插入（依赖唯一键 uk_owner_name(owner_id, name)） */
    @Insert("insert into jb_skill_gap(name, done, owner_id) values(#{name}, #{done}, #{ownerId}) "
            + "on duplicate key update done = values(done)")
    int upsertByOwner(@Param("name") String name, @Param("done") Integer done, @Param("ownerId") Integer ownerId);

    default int upsert(String name, Integer done) {
        return upsertByOwner(name, done, AuthContext.ownerId());
    }
}
