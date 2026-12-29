package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RateLimitService {

    private static final long RULE_CACHE_MILLIS = 60_000L;

    private final RateLimitRuleMapper ruleMapper;
    private final RateRequestLogMapper requestLogMapper;
    private final UserDailyQuotaMapper quotaMapper;
    private final Map<String, CachedRule> cache = new ConcurrentHashMap<>();

    public void check(String dimension, Long userId) {
        checkPerMinute(dimension, userId);
        checkPerDay(dimension, userId);
    }

    public RateLimitRule getRule(String dimension) {
        CachedRule cached = cache.get(dimension);
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.at < RULE_CACHE_MILLIS) {
            return cached.rule;
        }
        RateLimitRule rule = ruleMapper.selectOne(new LambdaQueryWrapper<RateLimitRule>()
                .eq(RateLimitRule::getDimension, dimension));
        cache.put(dimension, new CachedRule(rule, now));
        return rule;
    }

    public void evictCache() {
        cache.clear();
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

    private record CachedRule(RateLimitRule rule, long at) {
    }
}