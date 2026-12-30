package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RateLimitService {

    public static final int DEFAULT_WINDOW_SECONDS = 60;
    public static final int MIN_WINDOW_SECONDS = 1;
    public static final int MAX_WINDOW_SECONDS = 86400;
    public static final int PER_DAY_WINDOW_SECONDS = 86400;
    public static final int MIN_RETENTION_SECONDS = 3600;

    private final RateLimitRuleMapper ruleMapper;
    private final RateRequestLogMapper requestLogMapper;
    private final UserDailyQuotaMapper quotaMapper;

    /**
     * 同一事务内按用户行锁串行化判断与计数：分钟窗口统计与日配额消费都必须看到前一个请求已提交的结果，
     * 多实例部署下仍以数据库行锁为准。
     */
    @Transactional(rollbackFor = Exception.class)
    public void check(String dimension, Long userId) {
        RateLimitRule minuteRule = getEnabledRule(dimension + ":perMinute");
        RateLimitRule dayRule = getEnabledRule(dimension + ":perDay");
        if (minuteRule == null && dayRule == null) {
            return;
        }
        LocalDate statDate = LocalDate.now();
        int dayLimit = dayRule == null ? 0 : dayRule.getLimitCount();
        // INSERT ... ON DUPLICATE KEY UPDATE 在行已存在时直接持有排他锁，避免先 INSERT IGNORE 再升级锁的死锁
        quotaMapper.ensureRow(userId, statDate, dayLimit);
        if (minuteRule != null) {
            quotaMapper.lockForUpdate(userId, statDate);
            checkPerMinute(minuteRule, dimension, userId);
        }
        if (dayRule != null && quotaMapper.consume(userId, statDate, dayLimit) == 0) {
            throw new BizException(ErrorCode.RATE_LIMITED);
        }
    }

    public RateLimitRule getRule(String dimension) {
        return ruleMapper.selectOne(new LambdaQueryWrapper<RateLimitRule>()
                .eq(RateLimitRule::getDimension, dimension));
    }

    private RateLimitRule getEnabledRule(String key) {
        RateLimitRule rule = getRule(key);
        if (rule == null || rule.getEnabled() == null || rule.getEnabled() != 1) {
            return null;
        }
        return rule;
    }

    private void checkPerMinute(RateLimitRule rule, String dimension, Long userId) {
        int window = rule.getWindowSeconds() == null ? DEFAULT_WINDOW_SECONDS : rule.getWindowSeconds();
        LocalDateTime now = LocalDateTime.now();
        // FOR UPDATE 当前读，确保读到其他实例在本事务获得行锁前已提交的日志
        List<Long> recent = requestLogMapper.selectIdsSinceForUpdate(userId, dimension, now.minusSeconds(window));
        if (recent.size() >= rule.getLimitCount()) {
            throw new BizException(ErrorCode.RATE_LIMITED);
        }
        RateRequestLog log = new RateRequestLog();
        log.setUserId(userId);
        log.setDimension(dimension);
        log.setRequestTime(now);
        requestLogMapper.insert(log);
    }
}
