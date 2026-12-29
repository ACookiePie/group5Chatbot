package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.entity.LoginLogEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface LoginLogMapper extends BaseMapper<LoginLogEntity> {

    @Select("""
            SELECT COUNT(*)
            FROM login_log
            WHERE username = #{username}
              AND ip = #{ip}
              AND result = 0
              AND create_time >= #{since}
            """)
    int countRecentFailures(
            @Param("username") String username,
            @Param("ip") String ip,
            @Param("since") LocalDateTime since
    );
}
