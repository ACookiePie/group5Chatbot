package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberProfileEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface MemberProfileMapper extends BaseMapper<MemberProfileEntity> {

    @Update("""
            UPDATE member_profile
            SET user_id = NULL, deleted = 1, updated_at = #{now}
            WHERE id = #{id} AND deleted = 0
            """)
    int detachAndSoftDelete(@Param("id") Long id, @Param("now") LocalDateTime now);
}
