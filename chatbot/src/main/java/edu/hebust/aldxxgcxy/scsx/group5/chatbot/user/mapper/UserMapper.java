package edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface UserMapper extends BaseMapper<UserEntity> {

    @Select("SELECT COUNT(*) FROM sys_user WHERE username = #{username}")
    int countByUsernameIncludingDeleted(@Param("username") String username);

    @Update("""
            UPDATE sys_user
            SET token_version = token_version + 1, updated_at = #{now}
            WHERE id = #{id} AND deleted = 0
            """)
    int incrementTokenVersion(@Param("id") Long id, @Param("now") LocalDateTime now);
}
