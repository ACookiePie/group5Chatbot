package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
public class PendingActionService {

    public static final int EXPIRE_MINUTES = 5;
    public static final int CONFIRMED_STALE_MINUTES = 10;
    public static final String MSG_MISSING_CONTEXT = "生成待确认提案需要用户、会话与消息上下文";
    public static final String MSG_CONFIRMED_TIMEOUT = "确认处理超时，已标记失败";
    private static final int ERROR_MAX_CHARS = 500;

    private final PendingActionMapper mapper;
    private final ObjectProvider<ActionHandler> handlerProvider;
    private final PlatformTransactionManager transactionManager;

    public PendingActionService(PendingActionMapper mapper, ObjectProvider<ActionHandler> handlerProvider,
                                PlatformTransactionManager transactionManager) {
        this.mapper = mapper;
        this.handlerProvider = handlerProvider;
        this.transactionManager = transactionManager;
    }

    public PendingAction propose(ProposeCommand cmd) {
        if (cmd == null || cmd.userId() == null || cmd.sessionId() == null || cmd.messageId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, MSG_MISSING_CONTEXT);
        }
        String key = md5(cmd.userId() + "|" + cmd.sessionId() + "|" + cmd.messageId() + "|" + cmd.toolName() + "|"
                + cmd.payloadJson());
        PendingAction existing = selectByIdempotencyKey(key);
        if (existing != null) {
            return expireIfStale(existing);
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
        try {
            mapper.insert(action);
            return action;
        } catch (DuplicateKeyException e) {
            PendingAction concurrent = selectByIdempotencyKey(key);
            if (concurrent != null) {
                return expireIfStale(concurrent);
            }
            throw e;
        }
    }

    public PendingAction get(Long id) {
        return mapper.selectById(id);
    }

    public PendingAction confirm(Long id, Long userId) {
        PendingAction action = loadOwned(id, userId);
        expireIfOverdue(id, action);
        if ("EXPIRED".equals(action.getStatus())) {
            throw new BizException(ErrorCode.ACTION_NOT_FOUND);
        }
        if (!"PROPOSED".equals(action.getStatus())) {
            throw new BizException(ErrorCode.ACTION_PROCESSED);
        }
        try {
            return executeInTransaction(id, action);
        } catch (ConfirmConflictException e) {
            throw e.conflict();
        } catch (BizException e) {
            recordFailure(id, e.getMessage());
            throw e;
        } catch (Exception e) {
            recordFailure(id, e.getMessage());
            log.warn("pending action execute failed: id={}, error={}", id, safeError(e.getMessage()));
            throw new BizException(ErrorCode.INTERNAL_ERROR);
        }
    }

    public PendingAction reject(Long id, Long userId) {
        PendingAction action = loadOwned(id, userId);
        expireIfOverdue(id, action);
        if ("EXPIRED".equals(action.getStatus())) {
            throw new BizException(ErrorCode.ACTION_NOT_FOUND);
        }
        if (!"PROPOSED".equals(action.getStatus())) {
            throw new BizException(ErrorCode.ACTION_PROCESSED);
        }
        if (mapper.casStatus(id, "PROPOSED", "REJECTED") == 0) {
            throw resolveConflict(id);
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
            log.warn("pending_action expire failed: {}", safeError(e.getMessage()));
        }
        try {
            String result = JsonUtil.toJson(Map.of("error", MSG_CONFIRMED_TIMEOUT));
            int rows = mapper.failStaleConfirmed(LocalDateTime.now().minusMinutes(CONFIRMED_STALE_MINUTES), result);
            if (rows > 0) {
                log.info("pending_action stale confirmed failed, rows={}", rows);
            }
        } catch (Exception e) {
            log.warn("pending_action stale confirmed cleanup failed: {}", safeError(e.getMessage()));
        }
    }

    private PendingAction executeInTransaction(Long id, PendingAction action) {
        if (transactionManager == null) {
            throw new IllegalStateException("PlatformTransactionManager 未配置");
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        return template.execute(status -> {
            if (mapper.casStatus(id, "PROPOSED", "CONFIRMED") == 0) {
                throw new ConfirmConflictException(resolveConflict(id));
            }
            ActionHandler handler = findHandler(action.getActionType());
            if (handler == null) {
                throw new BizException(ErrorCode.STATE_ERROR, "未找到执行器: " + action.getActionType());
            }
            String resultJson = handler.execute(action);
            if (resultJson == null) {
                resultJson = "{}";
            }
            mapper.markExecuted(id, resultJson);
            action.setStatus("EXECUTED");
            action.setResultJson(resultJson);
            action.setExecutedAt(LocalDateTime.now());
            return action;
        });
    }

    private void expireIfOverdue(Long id, PendingAction action) {
        if (!isExpiredProposed(action)) {
            return;
        }
        if (mapper.casStatus(id, "PROPOSED", "EXPIRED") == 0) {
            throw resolveConflict(id);
        }
        throw new BizException(ErrorCode.ACTION_NOT_FOUND);
    }

    private PendingAction expireIfStale(PendingAction action) {
        if (!isExpiredProposed(action)) {
            return action;
        }
        int rows = mapper.casStatus(action.getId(), "PROPOSED", "EXPIRED");
        PendingAction latest = mapper.selectById(action.getId());
        if (latest != null) {
            return latest;
        }
        if (rows > 0) {
            action.setStatus("EXPIRED");
        }
        return action;
    }

    private BizException resolveConflict(Long id) {
        PendingAction latest = mapper.selectById(id);
        if (latest == null) {
            return new BizException(ErrorCode.ACTION_NOT_FOUND);
        }
        if ("EXPIRED".equals(latest.getStatus()) || isExpiredProposed(latest)) {
            return new BizException(ErrorCode.ACTION_NOT_FOUND);
        }
        return new BizException(ErrorCode.ACTION_PROCESSED);
    }

    private void recordFailure(Long id, String message) {
        try {
            mapper.markFailed(id, JsonUtil.toJson(Map.of("error", safeError(message))));
        } catch (Exception e) {
            log.warn("pending action mark failed error: id={}, error={}", id, safeError(e.getMessage()));
        }
    }

    private PendingAction selectByIdempotencyKey(String key) {
        return mapper.selectOne(new LambdaQueryWrapper<PendingAction>()
                .eq(PendingAction::getIdempotencyKey, key));
    }

    private static boolean isExpiredProposed(PendingAction action) {
        return "PROPOSED".equals(action.getStatus()) && action.getExpireAt() != null
                && action.getExpireAt().isBefore(LocalDateTime.now());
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

    private static String safeError(String message) {
        if (message == null) {
            return "";
        }
        String masked = MaskUtil.maskJson(message);
        return masked.length() > ERROR_MAX_CHARS ? masked.substring(0, ERROR_MAX_CHARS) : masked;
    }

    private String md5(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("MD5 不可用", e);
        }
    }

    private static final class ConfirmConflictException extends RuntimeException {
        private final BizException conflict;

        ConfirmConflictException(BizException conflict) {
            super(conflict.getMessage());
            this.conflict = conflict;
        }

        BizException conflict() {
            return conflict;
        }
    }

    public record ProposeCommand(Long userId, Long sessionId, Long messageId, String toolName, String actionType,
                                 String title, String payloadJson, String previewJson) {
    }
}
