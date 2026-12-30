package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RateLimitService {

    private final RateLimitRuleMapper ruleMapper;
    private final RateRequestLogMapper requestLogMapper;
    private final UserDailyQuotaMapper quotaMapper;

    public void check(String dimension, Long userId) {
        checkPerMinute(dimension, userId);
        checkPerDay(dimension, userId);
    }

    public RateLimitRule getRule(String dimension) {
        return ruleMapper.selectOne(new LambdaQueryWrapper<RateLimitRule>()
                .eq(RateLimitRule::getDimension, dimension));
    }

    private void checkPerMinute(String dimension, Long userId) {
        RateLimitRule rule = getRule(dimension + ":perMinute");
        if (rule == null || rule.getEnabled() == null || rule.getEnabled() != 1) {
            return;
        }
        int window = rule.getWindowSeconds() == null ? 60 : rule.getWindowSeconds();
        LocalDateTime now = LocalDateTime.now();
        RateRequestLog log = new RateRequestLog();
        log.setUserId(userId);
        log.setDimension(dimension);
        log.setRequestTime(now);
        requestLogMapper.insert(log);
        int used = requestLogMapper.countSince(userId, dimension, now.minusSeconds(window));
        if (used > rule.getLimitCount()) {
            requestLogMapper.deleteById(log.getId());
            throw new BizException(ErrorCode.RATE_LIMITED);
        }
    }

    private void checkPerDay(String dimension, Long userId) {
        RateLimitRule rule = getRule(dimension + ":perDay");
        if (rule == null || rule.getEnabled() == null || rule.getEnabled() != 1) {
            return;
        }
        LocalDate statDate = LocalDate.now();
        quotaMapper.insertIgnore(userId, statDate, rule.getLimitCount());
        if (quotaMapper.consume(userId, statDate, rule.getLimitCount()) == 0) {
            throw new BizException(ErrorCode.RATE_LIMITED);
        }
    }
}