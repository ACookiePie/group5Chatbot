package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.RateLimitRuleResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.UpdateRateLimitRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitRule;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitRuleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdminRateLimitServiceTest {

    private RateLimitRuleMapper ruleMapper;
    private AdminRateLimitService service;

    @BeforeEach
    void setUp() {
        ruleMapper = mock(RateLimitRuleMapper.class);
        service = new AdminRateLimitService(ruleMapper);
    }

    @Test
    void rejectsPerDayWindowOtherThanOneDay() {
        when(ruleMapper.selectOne(any())).thenReturn(rule("chat:perDay", 86400));

        BizException error = assertThrows(BizException.class, () -> service.update("chat:perDay",
                new UpdateRateLimitRequest(200, 3600, 1, null)));

        assertEquals(ErrorCode.BAD_REQUEST, error.getErrorCode());
        verify(ruleMapper, never()).updateById(any(RateLimitRule.class));
    }

    @Test
    void acceptsPerDayWindowOfOneDay() {
        when(ruleMapper.selectOne(any())).thenReturn(rule("chat:perDay", 86400));

        RateLimitRuleResponse response = service.update("chat:perDay",
                new UpdateRateLimitRequest(300, 86400, 1, null));

        assertEquals(300, response.limitCount());
        assertEquals(86400, response.windowSeconds());
    }

    @Test
    void rejectsPerMinuteWindowOutOfRange() {
        when(ruleMapper.selectOne(any())).thenReturn(rule("chat:perMinute", 60));

        BizException error = assertThrows(BizException.class, () -> service.update("chat:perMinute",
                new UpdateRateLimitRequest(5, 0, 1, null)));

        assertEquals(ErrorCode.BAD_REQUEST, error.getErrorCode());
        verify(ruleMapper, never()).updateById(any(RateLimitRule.class));
    }

    @Test
    void acceptsPerMinuteWindowWithinRange() {
        when(ruleMapper.selectOne(any())).thenReturn(rule("chat:perMinute", 60));

        RateLimitRuleResponse response = service.update("chat:perMinute",
                new UpdateRateLimitRequest(5, 120, 1, "调整后"));

        assertEquals(5, response.limitCount());
        assertEquals(120, response.windowSeconds());
    }

    private static RateLimitRule rule(String dimension, int windowSeconds) {
        RateLimitRule rule = new RateLimitRule();
        rule.setId(1L);
        rule.setDimension(dimension);
        rule.setLimitCount(20);
        rule.setWindowSeconds(windowSeconds);
        rule.setEnabled(1);
        rule.setDescription("初始");
        return rule;
    }
}
