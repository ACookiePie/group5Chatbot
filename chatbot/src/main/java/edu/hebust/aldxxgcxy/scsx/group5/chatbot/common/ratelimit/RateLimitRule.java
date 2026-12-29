package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("rate_limit_rule")
public class RateLimitRule {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String dimension;
    private Integer limitCount;
    private Integer windowSeconds;
    private Integer enabled;
    private String description;
    private LocalDateTime updateTime;
}