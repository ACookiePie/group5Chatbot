package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import java.time.LocalDate;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface UserDailyQuotaMapper {

    @Insert("insert into user_daily_quota(user_id, stat_date, used, limit_count) "
            + "values(#{userId}, #{statDate}, 0, #{limitCount}) "
            + "on duplicate key update user_id = user_id")
    int ensureRow(@Param("userId") Long userId, @Param("statDate") LocalDate statDate,
                  @Param("limitCount") Integer limitCount);

    @Select("select user_id from user_daily_quota where user_id = #{userId} and stat_date = #{statDate} for update")
    Long lockForUpdate(@Param("userId") Long userId, @Param("statDate") LocalDate statDate);

    @Update("update user_daily_quota set used = used + 1, limit_count = #{limitCount} "
            + "where user_id = #{userId} and stat_date = #{statDate} and used < #{limitCount}")
    int consume(@Param("userId") Long userId, @Param("statDate") LocalDate statDate,
                @Param("limitCount") Integer limitCount);
}
