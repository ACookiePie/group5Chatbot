package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.RateLimitRuleResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.UpdateRateLimitRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitRule;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitRuleMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimitService;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminRateLimitService {

    private final RateLimitRuleMapper ruleMapper;

    public List<RateLimitRuleResponse> list() {
        return ruleMapper.selectList(new LambdaQueryWrapper<RateLimitRule>()
                        .orderByAsc(RateLimitRule::getDimension))
                .stream()
                .map(RateLimitRuleResponse::from)
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public RateLimitRuleResponse update(String dimension, UpdateRateLimitRequest request) {
        if (dimension == null || dimension.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "限流维度不能为空");
        }
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        String key = dimension.trim();
        RateLimitRule rule = ruleMapper.selectOne(new LambdaQueryWrapper<RateLimitRule>()
                .eq(RateLimitRule::getDimension, key));
        if (rule == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "限流规则不存在: " + key);
        }
        int enabled = request.enabled() == null ? rule.getEnabled() : request.enabled();
        int limit = request.limitCount() == null ? rule.getLimitCount() : request.limitCount();
        if (enabled == 1 && limit < 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "启用状态下限制次数必须大于 0");
        }
        Integer window = request.windowSeconds() == null ? rule.getWindowSeconds() : request.windowSeconds();
        if (window == null || window < RateLimitService.MIN_WINDOW_SECONDS
                || window > RateLimitService.MAX_WINDOW_SECONDS) {
            throw new BizException(ErrorCode.BAD_REQUEST, "窗口秒数必须在 1-86400 之间");
        }
        if (key.endsWith(":perDay") && window != RateLimitService.PER_DAY_WINDOW_SECONDS) {
            throw new BizException(ErrorCode.BAD_REQUEST, "按日限流窗口固定为 86400 秒");
        }
        rule.setLimitCount(limit);
        rule.setWindowSeconds(window);
        rule.setEnabled(enabled);
        if (request.description() != null) {
            rule.setDescription(request.description().trim());
        }
        rule.setUpdateTime(LocalDateTime.now());
        ruleMapper.updateById(rule);
        return RateLimitRuleResponse.from(rule);
    }
}
