package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitCleanupTask {

    private final RateRequestLogMapper requestLogMapper;
    private final RateLimitRuleMapper ruleMapper;

    @Scheduled(fixedDelay = 600_000L)
    public void cleanup() {
        try {
            int deleted = requestLogMapper.deleteBefore(LocalDateTime.now().minusSeconds(retentionSeconds()));
            if (deleted > 0) {
                log.info("rate_request_log cleaned, rows={}", deleted);
            }
        } catch (Exception e) {
            log.warn("rate_request_log cleanup failed: {}", e.getMessage());
        }
    }

    private int retentionSeconds() {
        List<RateLimitRule> rules = ruleMapper.selectList(new LambdaQueryWrapper<RateLimitRule>()
                .eq(RateLimitRule::getEnabled, 1));
        int maxWindow = RateLimitService.MIN_RETENTION_SECONDS;
        for (RateLimitRule rule : rules) {
            if (rule.getWindowSeconds() != null) {
                maxWindow = Math.max(maxWindow, rule.getWindowSeconds());
            }
        }
        return maxWindow;
    }
}
