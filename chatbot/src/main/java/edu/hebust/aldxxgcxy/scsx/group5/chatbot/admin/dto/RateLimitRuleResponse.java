package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitRule;
import java.time.LocalDateTime;

public record RateLimitRuleResponse(
        Long id,
        String dimension,
        Integer limitCount,
        Integer windowSeconds,
        Integer enabled,
        String description,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        LocalDateTime updateTime
) {
    public static RateLimitRuleResponse from(RateLimitRule rule) {
        return new RateLimitRuleResponse(
                rule.getId(),
                rule.getDimension(),
                rule.getLimitCount(),
                rule.getWindowSeconds(),
                rule.getEnabled(),
                rule.getDescription(),
                rule.getUpdateTime()
        );
    }
}
