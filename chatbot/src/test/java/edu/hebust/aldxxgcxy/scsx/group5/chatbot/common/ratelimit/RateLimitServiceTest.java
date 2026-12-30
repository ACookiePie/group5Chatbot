package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RateLimitServiceTest {

    private RateLimitRuleMapper ruleMapper;
    private RateRequestLogMapper requestLogMapper;
    private UserDailyQuotaMapper quotaMapper;
    private RateLimitService service;

    @BeforeEach
    void setUp() {
        ruleMapper = mock(RateLimitRuleMapper.class);
        requestLogMapper = mock(RateRequestLogMapper.class);
        quotaMapper = mock(UserDailyQuotaMapper.class);
        service = new RateLimitService(ruleMapper, requestLogMapper, quotaMapper);
    }

    @Test
    void allowsMinuteRequestBelowLimitAndInsertsLog() {
        when(ruleMapper.selectOne(any())).thenReturn(rule("chat:perMinute", 2, 60, 1), (RateLimitRule) null);
        when(requestLogMapper.selectIdsSinceForUpdate(eq(7L), eq("chat"), any(LocalDateTime.class)))
                .thenReturn(List.of(10L));

        service.check("chat", 7L);

        verify(quotaMapper).ensureRow(eq(7L), any(LocalDate.class), eq(0));
        verify(quotaMapper).lockForUpdate(eq(7L), any(LocalDate.class));
        ArgumentCaptor<RateRequestLog> captor = ArgumentCaptor.forClass(RateRequestLog.class);
        verify(requestLogMapper).insert(captor.capture());
        assertEquals(7L, captor.getValue().getUserId());
        assertEquals("chat", captor.getValue().getDimension());
        assertNotNull(captor.getValue().getRequestTime());
        verify(quotaMapper, never()).consume(any(), any(), any());
    }

    @Test
    void rejectsMinuteRequestAtLimitWithoutInsertingLog() {
        when(ruleMapper.selectOne(any())).thenReturn(rule("chat:perMinute", 2, 60, 1), (RateLimitRule) null);
        when(requestLogMapper.selectIdsSinceForUpdate(eq(7L), eq("chat"), any(LocalDateTime.class)))
                .thenReturn(List.of(10L, 11L));

        BizException error = assertThrows(BizException.class, () -> service.check("chat", 7L));

        assertEquals(ErrorCode.RATE_LIMITED, error.getErrorCode());
        verify(requestLogMapper, never()).insert(any(RateRequestLog.class));
    }

    @Test
    void rejectsWhenDailyQuotaConsumeReturnsZero() {
        when(ruleMapper.selectOne(any())).thenReturn((RateLimitRule) null, rule("chat:perDay", 5, 86400, 1));
        when(quotaMapper.consume(eq(7L), any(LocalDate.class), eq(5))).thenReturn(0);

        BizException error = assertThrows(BizException.class, () -> service.check("chat", 7L));

        assertEquals(ErrorCode.RATE_LIMITED, error.getErrorCode());
        verify(quotaMapper).ensureRow(eq(7L), any(LocalDate.class), eq(5));
        verify(quotaMapper, never()).lockForUpdate(any(), any());
    }

    @Test
    void allowsWhenDailyQuotaConsumeSucceeds() {
        when(ruleMapper.selectOne(any())).thenReturn((RateLimitRule) null, rule("chat:perDay", 5, 86400, 1));
        when(quotaMapper.consume(eq(7L), any(LocalDate.class), eq(5))).thenReturn(1);

        service.check("chat", 7L);

        verify(quotaMapper).consume(eq(7L), any(LocalDate.class), eq(5));
        verify(requestLogMapper, never()).insert(any(RateRequestLog.class));
    }

    private static RateLimitRule rule(String dimension, int limit, int window, int enabled) {
        RateLimitRule rule = new RateLimitRule();
        rule.setDimension(dimension);
        rule.setLimitCount(limit);
        rule.setWindowSeconds(window);
        rule.setEnabled(enabled);
        return rule;
    }
}
