package teach.aistar.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import teach.aistar.model.SkillGapMark;

import java.util.List;

/**
 * 技能缺口「已补」标记 jb_skill_gap
 */
@Mapper
public interface SkillGapMapper {

    @Select("select id, name, done, update_time from jb_skill_gap")
    List<SkillGapMark> findAll();

    @Select("select id, name, done, update_time from jb_skill_gap where name = #{name}")
    SkillGapMark findByName(@Param("name") String name);

    /** 有则更新勾选状态，无则插入 */
    @Insert("insert into jb_skill_gap(name, done) values(#{name}, #{done}) "
            + "on duplicate key update done = values(done)")
    int upsert(@Param("name") String name, @Param("done") Integer done);
}
