package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PendingActionMapper extends BaseMapper<PendingAction> {

    @Update("update pending_action set status = #{target}, update_time = now() "
            + "where id = #{id} and status = #{expected}")
    int casStatus(@Param("id") Long id, @Param("expected") String expected, @Param("target") String target);

    @Update("update pending_action set status = 'EXECUTED', result_json = #{result}, executed_at = now(), "
            + "update_time = now() where id = #{id}")
    int markExecuted(@Param("id") Long id, @Param("result") String result);

    @Update("update pending_action set status = 'FAILED', result_json = #{result}, executed_at = now(), "
            + "update_time = now() where id = #{id}")
    int markFailed(@Param("id") Long id, @Param("result") String result);

    @Update("update pending_action set status = 'EXPIRED', update_time = now() "
            + "where status = 'PROPOSED' and expire_at < now()")
    int expireOverdue();

    @Update("update pending_action set status = 'FAILED', result_json = #{result}, executed_at = now(), "
            + "update_time = now() where status = 'CONFIRMED' and update_time < #{cutoff}")
    int failStaleConfirmed(@Param("cutoff") LocalDateTime cutoff, @Param("result") String result);
}