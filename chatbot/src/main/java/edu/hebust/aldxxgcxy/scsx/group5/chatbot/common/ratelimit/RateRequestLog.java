package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("rate_request_log")
public class RateRequestLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String dimension;
    private LocalDateTime requestTime;
}