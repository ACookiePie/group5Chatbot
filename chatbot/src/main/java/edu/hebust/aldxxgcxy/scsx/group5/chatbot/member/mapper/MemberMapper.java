package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface MemberMapper extends BaseMapper<MemberEntity> {

    @Update("""
            UPDATE member
            SET phone = CONCAT('D', id), deleted = 1, update_time = #{now}
            WHERE id = #{id} AND deleted = 0
            """)
    int softDeleteAndReleasePhone(@Param("id") Long id, @Param("now") LocalDateTime now);
}
