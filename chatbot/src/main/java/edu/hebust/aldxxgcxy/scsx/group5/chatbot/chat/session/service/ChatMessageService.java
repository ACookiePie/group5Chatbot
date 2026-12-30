package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto.MessageResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatMessage;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.mapper.ChatMessageMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageQuery;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatMessageService {

    private static final Set<String> FINAL_STATUS = Set.of("success", "aborted", "error", "superseded");

    private final ChatMessageMapper messageMapper;
    private final ChatSessionService sessionService;

    /** 重新生成在会话行锁事务内完成校验、替换旧回复与落新助手消息。 */
    public record RegenerateStart(ChatMessage userMessage, ChatMessage assistantMessage) {
    }

    /**
     * 消息历史分页：按消息 id 倒序返回，前端渲染时再正序展示；默认过滤已被替换（superseded）的旧消息。
     */
    public PageResult<MessageResponse> listHistory(Long sessionId, Long userId, long page, long size) {
        return listHistory(sessionId, userId, page, size, false);
    }

    public PageResult<MessageResponse> listHistory(Long sessionId, Long userId, long page, long size,
                                                   boolean includeSuperseded) {
        sessionService.requireOwned(sessionId, userId);
        long p = PageQuery.normalizePage(page);
        long s = PageQuery.normalizeSize(size);
        LambdaQueryWrapper<ChatMessage> wrapper = new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId);
        if (!includeSuperseded) {
            wrapper.ne(ChatMessage::getStatus, "superseded");
        }
        wrapper.orderByDesc(ChatMessage::getId);
        IPage<ChatMessage> result = messageMapper.selectPage(new Page<>(p, s), wrapper);
        List<MessageResponse> list = result.getRecords().stream().map(MessageResponse::from).toList();
        return PageResult.of(list, result.getTotal(), p, s);
    }

    /**
     * 供 2 号组装上下文：取最近 limit 条未被替换且已结束的消息，按 id 正序返回。
     */
    public List<ChatMessage> listRecent(Long sessionId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        List<ChatMessage> desc = messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId)
                .notIn(ChatMessage::getStatus, List.of("superseded", "streaming"))
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT " + safeLimit));
        List<ChatMessage> asc = new ArrayList<>(desc);
        Collections.reverse(asc);
        return asc;
    }

    @Transactional(rollbackFor = Exception.class)
    public ChatMessage appendUserMessage(Long sessionId, Long userId, String content, String model,
                                         List<String> imageUrls) {
        sessionService.requireActiveOwned(sessionId, userId);
        sessionService.lockForUpdate(sessionId);
        LocalDateTime now = LocalDateTime.now();
        ChatMessage msg = new ChatMessage();
        msg.setSessionId(sessionId);
        msg.setUserId(userId);
        msg.setRole("user");
        msg.setContent(content == null ? "" : content);
        msg.setModel(model == null ? "" : model.trim());
        msg.setImageUrls(imageUrls == null || imageUrls.isEmpty() ? null : JsonUtil.toJson(imageUrls));
        msg.setPromptTokens(0);
        msg.setCompletionTokens(0);
        msg.setStatus("success");
        msg.setSeq(messageMapper.nextSeq(sessionId));
        msg.setCreateTime(now);
        msg.setUpdateTime(now);
        messageMapper.insert(msg);
        sessionService.touch(sessionId, msg.getModel());
        sessionService.autoTitleIfDefault(sessionId, content);
        return msg;
    }

    /**
     * 流式开始前先落一条 streaming 的助手消息，拿到 messageId 后再更新。
     */
    @Transactional(rollbackFor = Exception.class)
    public ChatMessage appendAssistantMessage(Long sessionId, Long userId, String model) {
        sessionService.requireActiveOwned(sessionId, userId);
        sessionService.lockForUpdate(sessionId);
        return insertAssistantMessage(sessionId, userId, model);
    }

    private ChatMessage insertAssistantMessage(Long sessionId, Long userId, String model) {
        LocalDateTime now = LocalDateTime.now();
        ChatMessage msg = new ChatMessage();
        msg.setSessionId(sessionId);
        msg.setUserId(userId);
        msg.setRole("assistant");
        msg.setContent("");
        msg.setModel(model == null ? "" : model.trim());
        msg.setPromptTokens(0);
        msg.setCompletionTokens(0);
        msg.setStatus("streaming");
        msg.setSeq(messageMapper.nextSeq(sessionId));
        msg.setCreateTime(now);
        msg.setUpdateTime(now);
        messageMapper.insert(msg);
        sessionService.touch(sessionId, msg.getModel());
        return msg;
    }

    /**
     * 仅允许把仍处于 streaming 的助手消息更新为终态；已被其他操作 superseded 的消息返回 null，
     * 调用方不得再覆盖，避免同一条用户消息出现多条可见助手回复。
     */
    @Transactional(rollbackFor = Exception.class)
    public ChatMessage updateAssistantMessage(Long sessionId, Long userId, Long messageId, String content,
                                              String status, String errorMsg, Integer promptTokens,
                                              Integer completionTokens, List<Map<String, Object>> references) {
        sessionService.requireOwned(sessionId, userId);
        if (messageId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "messageId 不能为空");
        }
        String finalStatus = status == null || status.isBlank() ? "success" : status.trim();
        if (!FINAL_STATUS.contains(finalStatus)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "非法消息状态: " + finalStatus);
        }
        ChatMessage existing = messageMapper.selectById(messageId);
        if (existing == null || !sessionId.equals(existing.getSessionId()) || !userId.equals(existing.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "消息不存在");
        }
        if (!"assistant".equals(existing.getRole())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "只能更新助手消息");
        }
        LambdaUpdateWrapper<ChatMessage> upd = new LambdaUpdateWrapper<ChatMessage>()
                .eq(ChatMessage::getId, messageId)
                .eq(ChatMessage::getStatus, "streaming")
                .set(ChatMessage::getStatus, finalStatus)
                .set(ChatMessage::getUpdateTime, LocalDateTime.now());
        if (content != null) {
            upd.set(ChatMessage::getContent, content);
        }
        if (errorMsg != null) {
            upd.set(ChatMessage::getErrorMsg, errorMsg.length() > 500 ? errorMsg.substring(0, 500) : errorMsg);
        }
        if (promptTokens != null) {
            upd.set(ChatMessage::getPromptTokens, Math.max(0, promptTokens));
        }
        if (completionTokens != null) {
            upd.set(ChatMessage::getCompletionTokens, Math.max(0, completionTokens));
        }
        if (references != null) {
            upd.set(ChatMessage::getReferencesJson, references.isEmpty() ? null : JsonUtil.toJson(references));
        }
        int updated = messageMapper.update(null, upd);
        if (updated == 0) {
            log.warn("assistant message {} is no longer streaming, skip terminal status={}", messageId, finalStatus);
            return null;
        }
        return messageMapper.selectById(messageId);
    }

    /**
     * 编辑重发前更新用户消息内容/模型/图片；消息必须属于当前用户的未归档会话。
     */
    @Transactional(rollbackFor = Exception.class)
    public ChatMessage updateUserMessage(Long sessionId, Long userId, Long messageId, String content,
                                         String model, List<String> imageUrls) {
        sessionService.requireActiveOwned(sessionId, userId);
        sessionService.lockForUpdate(sessionId);
        if (messageId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "messageId 不能为空");
        }
        ChatMessage existing = messageMapper.selectById(messageId);
        if (existing == null || !sessionId.equals(existing.getSessionId()) || !userId.equals(existing.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "消息不存在");
        }
        if (!"user".equals(existing.getRole())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "只能更新用户消息");
        }
        if ("superseded".equals(existing.getStatus())) {
            throw new BizException(ErrorCode.STATE_ERROR, "消息已被替换，不能编辑");
        }
        // 显式 set 才能把 image_urls 清成 NULL；updateById 的 NOT_NULL 策略会忽略 null 字段。
        LambdaUpdateWrapper<ChatMessage> upd = new LambdaUpdateWrapper<ChatMessage>()
                .eq(ChatMessage::getId, messageId)
                .set(ChatMessage::getContent, content == null ? "" : content)
                .set(ChatMessage::getUpdateTime, LocalDateTime.now());
        if (model != null && !model.isBlank()) {
            upd.set(ChatMessage::getModel, model.trim());
        }
        if (imageUrls != null) {
            upd.set(ChatMessage::getImageUrls, imageUrls.isEmpty() ? null : JsonUtil.toJson(imageUrls));
        }
        messageMapper.update(null, upd);
        sessionService.touch(sessionId, model);
        sessionService.autoTitleIfDefault(sessionId, content);
        return messageMapper.selectById(messageId);
    }

    /**
     * 供 2 号 /edit 在单事务内完成“更新用户消息 + 替换其后消息”，避免两次调用之间的并发追加被误替换。
     */
    @Transactional(rollbackFor = Exception.class)
    public ChatMessage updateUserMessageAndSupersede(Long sessionId, Long userId, Long messageId, String content,
                                                     String model, List<String> imageUrls) {
        ChatMessage updated = updateUserMessage(sessionId, userId, messageId, content, model, imageUrls);
        supersedeFrom(sessionId, messageId);
        return updated;
    }

    /**
     * 编辑重发：在会话行锁事务内更新用户消息、替换其后消息并落一条新的 streaming 助手消息。
     */
    @Transactional(rollbackFor = Exception.class)
    public ChatMessage editAndAppendAssistant(Long sessionId, Long userId, Long messageId, String content,
                                              String model, List<String> imageUrls) {
        updateUserMessageAndSupersede(sessionId, userId, messageId, content, model, imageUrls);
        return insertAssistantMessage(sessionId, userId, model);
    }

    /**
     * 重新生成：在会话行锁事务内确认锚点仍是该会话最新的未替换用户消息（否则 40901），
     * 只替换该用户消息之后的旧助手回复，并落一条新的 streaming 助手消息。
     */
    @Transactional(rollbackFor = Exception.class)
    public RegenerateStart startRegenerate(Long sessionId, Long userId, Long anchorMessageId, String model) {
        sessionService.requireActiveOwned(sessionId, userId);
        sessionService.lockForUpdate(sessionId);
        if (anchorMessageId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "缺少要重新生成的用户消息");
        }
        ChatMessage anchor = messageMapper.selectById(anchorMessageId);
        if (anchor == null || !sessionId.equals(anchor.getSessionId()) || !userId.equals(anchor.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "消息不存在");
        }
        if (!"user".equals(anchor.getRole())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "只能重新生成用户消息");
        }
        if ("superseded".equals(anchor.getStatus())) {
            throw new BizException(ErrorCode.STATE_ERROR, "消息已被替换，不能重新生成");
        }
        ChatMessage latestUser = messageMapper.selectOne(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId)
                .eq(ChatMessage::getRole, "user")
                .ne(ChatMessage::getStatus, "superseded")
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT 1"));
        if (latestUser == null || !anchorMessageId.equals(latestUser.getId())) {
            throw new BizException(ErrorCode.STATE_ERROR, "对话已更新，请重新生成最新消息");
        }
        ChatMessage superseded = new ChatMessage();
        superseded.setStatus("superseded");
        superseded.setUpdateTime(LocalDateTime.now());
        messageMapper.update(superseded, new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId)
                .eq(ChatMessage::getRole, "assistant")
                .gt(ChatMessage::getId, anchorMessageId)
                .ne(ChatMessage::getStatus, "superseded"));
        ChatMessage assistant = insertAssistantMessage(sessionId, userId, model);
        return new RegenerateStart(anchor, assistant);
    }

    /**
     * 编辑重发 / 重新生成时把指定消息之后的消息标记为 superseded。
     */
    @Transactional(rollbackFor = Exception.class)
    public int supersedeFrom(Long sessionId, Long afterMessageId) {
        if (sessionId == null || afterMessageId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "sessionId 与 messageId 不能为空");
        }
        sessionService.lockForUpdate(sessionId);
        ChatMessage anchor = messageMapper.selectById(afterMessageId);
        if (anchor == null || !sessionId.equals(anchor.getSessionId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "消息不存在或不属于该会话");
        }
        ChatMessage upd = new ChatMessage();
        upd.setStatus("superseded");
        upd.setUpdateTime(LocalDateTime.now());
        return messageMapper.update(upd, new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, sessionId)
                .gt(ChatMessage::getId, afterMessageId)
                .ne(ChatMessage::getStatus, "superseded"));
    }

    /**
     * 服务启动时回收上次进程异常退出遗留的 streaming 消息。
     */
    public int recoverStuckStreamingMessages() {
        ChatMessage upd = new ChatMessage();
        upd.setStatus("error");
        upd.setErrorMsg("服务重启，流式响应已中断");
        upd.setUpdateTime(LocalDateTime.now());
        return messageMapper.update(upd, new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getStatus, "streaming"));
    }
}
