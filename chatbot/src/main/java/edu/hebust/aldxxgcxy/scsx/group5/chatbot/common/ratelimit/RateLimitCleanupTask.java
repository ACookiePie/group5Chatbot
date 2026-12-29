package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitCleanupTask {

    private final RateRequestLogMapper requestLogMapper;

    @Scheduled(fixedDelay = 600_000L)
    public void cleanup() {
        try {
            int deleted = requestLogMapper.deleteBefore(LocalDateTime.now().minusHours(1));
            if (deleted > 0) {
                log.info("rate_request_log cleaned, rows={}", deleted);
            }
        } catch (Exception e) {
            log.warn("rate_request_log cleanup failed: {}", e.getMessage());
        }
    }
}