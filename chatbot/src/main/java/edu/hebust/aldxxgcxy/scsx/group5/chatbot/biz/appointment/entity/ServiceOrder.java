package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("service_order")
public class ServiceOrder {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long memberId;
    private String project;
    private String serverName;
    private LocalDateTime startTime;
    private String status;
    private String materialNote;
    private Long createdBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
