package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class PendingActionService {

    public static final int EXPIRE_MINUTES = 5;
    public static final String MSG_MISSING_CONTEXT = "生成待确认提案需要用户、会话与消息上下文";

    private final PendingActionMapper mapper;
    private final ObjectProvider<ActionHandler> handlerProvider;

    public PendingActionService(PendingActionMapper mapper, ObjectProvider<ActionHandler> handlerProvider) {
        this.mapper = mapper;
        this.handlerProvider = handlerProvider;
    }

    public PendingAction propose(ProposeCommand cmd) {
        if (cmd == null || cmd.userId() == null || cmd.sessionId() == null || cmd.messageId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, MSG_MISSING_CONTEXT);
        }
        String key = md5(cmd.userId() + "|" + cmd.sessionId() + "|" + cmd.messageId() + "|" + cmd.toolName() + "|"
                + cmd.payloadJson());
        PendingAction existing = mapper.selectOne(new LambdaQueryWrapper<PendingAction>()
                .eq(PendingAction::getIdempotencyKey, key));
        if (existing != null) {
            return existing;
        }
        LocalDateTime now = LocalDateTime.now();
        PendingAction action = new PendingAction();
        action.setUserId(cmd.userId());
        action.setSessionId(cmd.sessionId());
        action.setMessageId(cmd.messageId());
        action.setToolName(cmd.toolName());
        action.setActionType(cmd.actionType());
        action.setTitle(cmd.title());
        action.setPayloadJson(cmd.payloadJson());
        action.setPreviewJson(cmd.previewJson());
        action.setStatus("PROPOSED");
        action.setIdempotencyKey(key);
        action.setExpireAt(now.plusMinutes(EXPIRE_MINUTES));
        action.setCreateTime(now);
        action.setUpdateTime(now);
        mapper.insert(action);
        return action;
    }

    public PendingAction get(Long id) {
        return mapper.selectById(id);
    }

    public PendingAction confirm(Long id, Long userId) {
        PendingAction action = loadOwned(id, userId);
        if ("PROPOSED".equals(action.getStatus()) && action.getExpireAt() != null
                && action.getExpireAt().isBefore(LocalDateTime.now())) {
            mapper.casStatus(id, "PROPOSED", "EXPIRED");
            throw new BizException(ErrorCode.ACTION_NOT_FOUND);
        }
        if (!"PROPOSED".equals(action.getStatus())) {
            throw new BizException(ErrorCode.ACTION_PROCESSED);
        }
        if (mapper.casStatus(id, "PROPOSED", "CONFIRMED") == 0) {
            throw new BizException(ErrorCode.ACTION_PROCESSED);
        }
        ActionHandler handler = findHandler(action.getActionType());
        if (handler == null) {
            mapper.markFailed(id, JsonUtil.toJson(Map.of("error", "未找到执行器")));
            throw new BizException(ErrorCode.STATE_ERROR, "未找到执行器: " + action.getActionType());
        }
        try {
            String result = handler.execute(action);
            String resultJson = result == null ? "{}" : result;
            mapper.markExecuted(id, resultJson);
            action.setStatus("EXECUTED");
            action.setResultJson(resultJson);
            action.setExecutedAt(LocalDateTime.now());
            return action;
        } catch (BizException e) {
            mapper.markFailed(id, JsonUtil.toJson(Map.of("error", String.valueOf(e.getMessage()))));
            throw e;
        } catch (Exception e) {
            log.warn("pending action execute failed: {}", e.getMessage());
            mapper.markFailed(id, JsonUtil.toJson(Map.of("error", String.valueOf(e.getMessage()))));
            throw new BizException(ErrorCode.INTERNAL_ERROR, "执行失败: " + e.getMessage());
        }
    }

    public PendingAction reject(Long id, Long userId) {
        PendingAction action = loadOwned(id, userId);
        if ("PROPOSED".equals(action.getStatus()) && action.getExpireAt() != null
                && action.getExpireAt().isBefore(LocalDateTime.now())) {
            mapper.casStatus(id, "PROPOSED", "EXPIRED");
            throw new BizException(ErrorCode.ACTION_NOT_FOUND);
        }
        if (!"PROPOSED".equals(action.getStatus())) {
            throw new BizException(ErrorCode.ACTION_PROCESSED);
        }
        if (mapper.casStatus(id, "PROPOSED", "REJECTED") == 0) {
            throw new BizException(ErrorCode.ACTION_PROCESSED);
        }
        action.setStatus("REJECTED");
        return action;
    }

    @Scheduled(fixedDelay = 300_000L)
    public void expireOverdue() {
        try {
            int rows = mapper.expireOverdue();
            if (rows > 0) {
                log.info("pending_action expired, rows={}", rows);
            }
        } catch (Exception e) {
            log.warn("pending_action expire failed: {}", e.getMessage());
        }
    }

    private PendingAction loadOwned(Long id, Long userId) {
        PendingAction action = mapper.selectById(id);
        if (action == null) {
            throw new BizException(ErrorCode.ACTION_NOT_FOUND);
        }
        if (!action.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.ACCESS_DENIED);
        }
        return action;
    }

    private ActionHandler findHandler(String actionType) {
        return handlerProvider.stream()
                .filter(h -> h.actionType().equals(actionType))
                .findFirst()
                .orElse(null);
    }

    private String md5(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public record ProposeCommand(Long userId, Long sessionId, Long messageId, String toolName, String actionType,
                                 String title, String payloadJson, String previewJson) {
    }
}
