package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RateLimitCleanupTaskTest {

    @Test
    void retainsAtLeastOneHourWhenEnabledWindowIsSmaller() {
        RateRequestLogMapper logMapper = mock(RateRequestLogMapper.class);
        RateLimitRuleMapper ruleMapper = mock(RateLimitRuleMapper.class);
        when(ruleMapper.selectList(any())).thenReturn(List.of(rule(60)));
        when(logMapper.deleteBefore(any())).thenReturn(0);

        LocalDateTime before = LocalDateTime.now();
        new RateLimitCleanupTask(logMapper, ruleMapper).cleanup();
        LocalDateTime after = LocalDateTime.now();

        ArgumentCaptor<LocalDateTime> captor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(logMapper).deleteBefore(captor.capture());
        LocalDateTime cutoff = captor.getValue();
        assertFalse(cutoff.isBefore(before.minusSeconds(3600)), "cutoff must be at least one hour old");
        assertFalse(cutoff.isAfter(after.minusSeconds(3599)));
    }

    @Test
    void retainsLargestEnabledRuleWindow() {
        RateRequestLogMapper logMapper = mock(RateRequestLogMapper.class);
        RateLimitRuleMapper ruleMapper = mock(RateLimitRuleMapper.class);
        when(ruleMapper.selectList(any())).thenReturn(List.of(rule(60), rule(7200)));
        when(logMapper.deleteBefore(any())).thenReturn(0);

        LocalDateTime before = LocalDateTime.now();
        new RateLimitCleanupTask(logMapper, ruleMapper).cleanup();
        LocalDateTime after = LocalDateTime.now();

        ArgumentCaptor<LocalDateTime> captor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(logMapper).deleteBefore(captor.capture());
        LocalDateTime cutoff = captor.getValue();
        assertFalse(cutoff.isBefore(before.minusSeconds(7200)));
        assertFalse(cutoff.isAfter(after.minusSeconds(7199)));
    }

    private static RateLimitRule rule(int windowSeconds) {
        RateLimitRule rule = new RateLimitRule();
        rule.setWindowSeconds(windowSeconds);
        rule.setEnabled(1);
        return rule;
    }
}
