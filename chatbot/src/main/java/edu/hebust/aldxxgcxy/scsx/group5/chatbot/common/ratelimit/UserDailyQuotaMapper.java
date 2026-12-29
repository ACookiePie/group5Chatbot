package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import java.time.LocalDate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserDailyQuotaMapper {

    @Insert("insert ignore into user_daily_quota(user_id, stat_date, used, limit_count) "
            + "values(#{userId}, #{statDate}, 0, #{limitCount})")
    int insertIgnore(@Param("userId") Long userId, @Param("statDate") LocalDate statDate,
                     @Param("limitCount") Integer limitCount);

    @Update("update user_daily_quota set used = used + 1, limit_count = #{limitCount} "
            + "where user_id = #{userId} and stat_date = #{statDate} and used < #{limitCount}")
    int consume(@Param("userId") Long userId, @Param("statDate") LocalDate statDate,
                @Param("limitCount") Integer limitCount);
}