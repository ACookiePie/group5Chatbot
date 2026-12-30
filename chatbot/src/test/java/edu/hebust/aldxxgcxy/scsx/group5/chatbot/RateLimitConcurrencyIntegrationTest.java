package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitRule;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitRuleMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class RateLimitConcurrencyIntegrationTest {

    private static final long TEST_USER_ID = 9_000_001L;
    private static final List<String> DIMENSIONS = List.of("chat:perMinute", "chat:perDay");

    @Autowired
    private RateLimitService rateLimitService;
    @Autowired
    private RateLimitRuleMapper rateLimitRuleMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final Map<String, RateLimitRule> originalRules = new HashMap<>();

    @BeforeEach
    void setUp() {
        originalRules.clear();
        for (String dimension : DIMENSIONS) {
            RateLimitRule rule = findRule(dimension);
            if (rule == null) {
                originalRules.put(dimension, null);
            } else {
                RateLimitRule snapshot = new RateLimitRule();
                snapshot.setId(rule.getId());
                snapshot.setDimension(rule.getDimension());
                snapshot.setLimitCount(rule.getLimitCount());
                snapshot.setWindowSeconds(rule.getWindowSeconds());
                snapshot.setEnabled(rule.getEnabled());
                snapshot.setDescription(rule.getDescription());
                snapshot.setUpdateTime(rule.getUpdateTime());
                originalRules.put(dimension, snapshot);
            }
        }
        cleanupUserData();
    }

    @AfterEach
    void tearDown() {
        cleanupUserData();
        for (Map.Entry<String, RateLimitRule> entry : originalRules.entrySet()) {
            RateLimitRule snapshot = entry.getValue();
            if (snapshot == null) {
                RateLimitRule current = findRule(entry.getKey());
                if (current != null) {
                    rateLimitRuleMapper.deleteById(current.getId());
                }
            } else {
                rateLimitRuleMapper.updateById(snapshot);
            }
        }
    }

    @Test
    void concurrentMinuteRequestsAllowExactlyLimit() throws Exception {
        setRule("chat:perMinute", 5, 60, 1);
        setRule("chat:perDay", 0, 86400, 0);
        int threads = 16;

        ConcurrentOutcome outcome = runConcurrently(threads, TEST_USER_ID, "chat");

        assertEquals(5, outcome.allowed(), "exactly limit concurrent requests must be allowed");
        assertEquals(threads - 5, outcome.limited(), "the rest must receive RATE_LIMITED");
        Integer logged = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rate_request_log WHERE user_id = ? AND dimension = 'chat'",
                Integer.class, TEST_USER_ID);
        assertEquals(5, logged);
    }

    @Test
    void concurrentDayRequestsAllowExactlyLimit() throws Exception {
        setRule("chat:perMinute", 0, 60, 0);
        setRule("chat:perDay", 4, 86400, 1);
        int threads = 12;

        ConcurrentOutcome outcome = runConcurrently(threads, TEST_USER_ID, "chat");

        assertEquals(4, outcome.allowed(), "exactly limit concurrent requests must be allowed");
        assertEquals(threads - 4, outcome.limited(), "the rest must receive RATE_LIMITED");
        Integer used = jdbcTemplate.queryForObject(
                "SELECT used FROM user_daily_quota WHERE user_id = ? AND stat_date = CURRENT_DATE()",
                Integer.class, TEST_USER_ID);
        assertEquals(4, used);
    }

    private ConcurrentOutcome runConcurrently(int threads, long userId, String dimension) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                Callable<Boolean> task = () -> {
                    ready.countDown();
                    assertTrue(start.await(10, TimeUnit.SECONDS), "start signal timeout");
                    try {
                        rateLimitService.check(dimension, userId);
                        return true;
                    } catch (BizException e) {
                        if (e.getErrorCode() == ErrorCode.RATE_LIMITED) {
                            return false;
                        }
                        throw e;
                    }
                };
                futures.add(pool.submit(task));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS), "workers not ready");
            start.countDown();
            int allowed = 0;
            for (Future<Boolean> future : futures) {
                if (future.get(30, TimeUnit.SECONDS)) {
                    allowed++;
                }
            }
            return new ConcurrentOutcome(allowed, threads - allowed);
        } finally {
            start.countDown();
            pool.shutdownNow();
            pool.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    private void setRule(String dimension, int limit, int window, int enabled) {
        RateLimitRule rule = findRule(dimension);
        if (rule == null) {
            rule = new RateLimitRule();
            rule.setDimension(dimension);
            rule.setLimitCount(limit);
            rule.setWindowSeconds(window);
            rule.setEnabled(enabled);
            rule.setDescription("");
            rule.setUpdateTime(LocalDateTime.now());
            rateLimitRuleMapper.insert(rule);
            return;
        }
        rule.setLimitCount(limit);
        rule.setWindowSeconds(window);
        rule.setEnabled(enabled);
        rule.setUpdateTime(LocalDateTime.now());
        rateLimitRuleMapper.updateById(rule);
    }

    private RateLimitRule findRule(String dimension) {
        return rateLimitRuleMapper.selectOne(new LambdaQueryWrapper<RateLimitRule>()
                .eq(RateLimitRule::getDimension, dimension));
    }

    private void cleanupUserData() {
        jdbcTemplate.update("DELETE FROM rate_request_log WHERE user_id = ?", TEST_USER_ID);
        jdbcTemplate.update("DELETE FROM user_daily_quota WHERE user_id = ?", TEST_USER_ID);
    }

    private record ConcurrentOutcome(int allowed, int limited) {
    }
}
