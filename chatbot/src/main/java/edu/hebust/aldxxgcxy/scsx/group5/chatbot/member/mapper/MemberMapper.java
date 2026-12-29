package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Mapper
public interface MemberMapper extends BaseMapper<MemberEntity> {

    @Update("""
            UPDATE member
            SET phone = CONCAT('D', id), deleted = 1, update_time = #{now}
            WHERE id = #{id} AND deleted = 0
            """)
    int softDeleteAndReleasePhone(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Select("""
            <script>
            SELECT id, name FROM member
            WHERE id IN
            <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>
            </script>
            """)
    List<MemberEntity> selectNamesByIdsIncludingDeleted(@Param("ids") Collection<Long> ids);

    @Select("""
            SELECT id FROM member
            WHERE name LIKE CONCAT('%', #{name}, '%') ESCAPE '!'
            ORDER BY id ASC
            LIMIT 500
            """)
    List<Long> selectIdsByNameLikeIncludingDeleted(@Param("name") String name);
}
