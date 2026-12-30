package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface RateRequestLogMapper extends BaseMapper<RateRequestLog> {

    @Select("select id from rate_request_log where user_id = #{userId} and dimension = #{dimension} "
            + "and request_time > #{since} for update")
    List<Long> selectIdsSinceForUpdate(@Param("userId") Long userId, @Param("dimension") String dimension,
                                       @Param("since") LocalDateTime since);

    @Delete("delete from rate_request_log where request_time < #{before}")
    int deleteBefore(@Param("before") LocalDateTime before);
}
