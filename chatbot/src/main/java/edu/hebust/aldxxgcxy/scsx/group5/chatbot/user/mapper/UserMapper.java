package edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface UserMapper extends BaseMapper<UserEntity> {

    @Select("SELECT COUNT(*) FROM sys_user WHERE username = #{username}")
    int countByUsernameIncludingDeleted(@Param("username") String username);

    @Select("""
            SELECT id FROM sys_user
            WHERE role = 'admin' AND status = 1 AND deleted = 0
            ORDER BY id
            FOR UPDATE
            """)
    List<Long> lockActiveAdminIds();

    @Select("""
            SELECT id, username, password, nickname, avatar, phone, role, status,
                   pwd_version AS pwdVersion, last_login_time AS lastLoginTime,
                   create_time AS createTime, update_time AS updateTime, deleted
            FROM sys_user
            WHERE id = #{id} AND deleted = 0
            FOR UPDATE
            """)
    UserEntity selectByIdForUpdate(@Param("id") Long id);

    @Update("""
            UPDATE sys_user
            SET pwd_version = pwd_version + 1, update_time = #{now}
            WHERE id = #{id} AND deleted = 0
            """)
    int incrementPwdVersion(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Update("""
            UPDATE sys_user
            SET pwd_version = pwd_version
                    + CASE WHEN status = 1 AND #{status} = 0 THEN 1 ELSE 0 END,
                status = #{status},
                update_time = #{now}
            WHERE id = #{id} AND deleted = 0
            """)
    int updateStatusAndInvalidate(
            @Param("id") Long id,
            @Param("status") Integer status,
            @Param("now") LocalDateTime now
    );

    @Update("""
            UPDATE sys_user
            SET last_login_time = #{now}, update_time = #{now}
            WHERE id = #{id} AND deleted = 0 AND status = 1
            """)
    int updateLoginTime(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Update("""
            UPDATE sys_user
            SET password = #{newHash}, pwd_version = pwd_version + 1, update_time = #{now}
            WHERE id = #{id} AND password = #{expectedHash} AND deleted = 0 AND status = 1
            """)
    int updatePassword(
            @Param("id") Long id,
            @Param("newHash") String newHash,
            @Param("expectedHash") String expectedHash,
            @Param("now") LocalDateTime now
    );
}
