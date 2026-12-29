package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.entity.ServiceOrder;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ServiceOrderMapper extends BaseMapper<ServiceOrder> {

    @Update("""
            UPDATE service_order
            SET status = #{target}, update_time = #{now}
            WHERE id = #{id} AND status = #{expected}
            """)
    int updateStatusIfCurrent(
            @Param("id") Long id,
            @Param("expected") String expected,
            @Param("target") String target,
            @Param("now") LocalDateTime now
    );
}
