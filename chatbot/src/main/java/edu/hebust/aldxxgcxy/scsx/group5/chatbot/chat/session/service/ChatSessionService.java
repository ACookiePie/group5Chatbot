package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto.CreateSessionRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto.SessionResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto.UpdateSessionRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatSession;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.mapper.ChatSessionMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.LikeEscape;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageQuery;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChatSessionService {

    public static final String DEFAULT_TITLE = "新对话";
    public static final int MAX_TITLE_LENGTH = 50;

    private final ChatSessionMapper sessionMapper;

    public PageResult<SessionResponse> list(Long userId, String keyword, Integer archived, long page, long size) {
        long p = PageQuery.normalizePage(page);
        long s = PageQuery.normalizeSize(size);
        int archivedFlag = archived == null ? 0 : archived;
        if (archivedFlag != 0 && archivedFlag != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "archived 只能为 0 或 1");
        }
        LambdaQueryWrapper<ChatSession> wrapper = new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getUserId, userId)
                .eq(ChatSession::getArchived, archivedFlag);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.apply("title LIKE CONCAT('%', {0}, '%') " + LikeEscape.ESCAPE_SQL,
                    LikeEscape.escape(keyword.trim()));
        }
        wrapper.orderByDesc(ChatSession::getPinned)
                .orderByDesc(ChatSession::getUpdateTime)
                .orderByDesc(ChatSession::getId);
        IPage<ChatSession> result = sessionMapper.selectPage(new Page<>(p, s), wrapper);
        List<SessionResponse> list = result.getRecords().stream().map(SessionResponse::from).toList();
        return PageResult.of(list, result.getTotal(), p, s);
    }

    public SessionResponse get(Long id, Long userId) {
        return SessionResponse.from(requireOwned(id, userId));
    }

    /**
     * 校验会话存在且属于当前用户；不存在（含已逻辑删除）抛 40400，属于他人抛 40301。
     */
    public ChatSession requireOwned(Long id, Long userId) {
        ChatSession session = id == null ? null : sessionMapper.selectById(id);
        if (session == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "会话不存在");
        }
        if (!session.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.ACCESS_DENIED, "无权访问该会话");
        }
        return session;
    }

    /**
     * 对话（2 号）入口校验：归属 + 未归档。
     */
    public ChatSession requireActiveOwned(Long id, Long userId) {
        ChatSession session = requireOwned(id, userId);
        if (session.getArchived() != null && session.getArchived() == 1) {
            throw new BizException(ErrorCode.STATE_ERROR, "会话已归档，不能继续对话");
        }
        return session;
    }

    /**
     * 在当前事务内锁定会话行，用于串行化同一会话的消息序号分配。
     */
    public void lockForUpdate(Long sessionId) {
        sessionMapper.lockById(sessionId);
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "SESSION", action = "CREATE")
    public SessionResponse create(Long userId, CreateSessionRequest request) {
        LocalDateTime now = LocalDateTime.now();
        ChatSession session = new ChatSession();
        session.setUserId(userId);
        String title = request == null ? null : request.getTitle();
        session.setTitle(normalizeTitle(title, DEFAULT_TITLE));
        String model = request == null ? null : request.getModel();
        session.setModel(model == null ? "" : model.trim());
        session.setPinned(0);
        session.setArchived(0);
        session.setDeleted(0);
        session.setCreateTime(now);
        session.setUpdateTime(now);
        sessionMapper.insert(session);
        return SessionResponse.from(session);
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "SESSION", action = "UPDATE")
    public SessionResponse update(Long id, Long userId, UpdateSessionRequest request) {
        requireOwned(id, userId);
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        ChatSession upd = new ChatSession();
        upd.setId(id);
        boolean changed = false;
        if (request.getTitle() != null) {
            upd.setTitle(normalizeTitle(request.getTitle(), null));
            changed = true;
        }
        if (request.getPinned() != null) {
            if (request.getPinned() != 0 && request.getPinned() != 1) {
                throw new BizException(ErrorCode.BAD_REQUEST, "pinned 只能为 0 或 1");
            }
            upd.setPinned(request.getPinned());
            changed = true;
        }
        if (request.getArchived() != null) {
            if (request.getArchived() != 0 && request.getArchived() != 1) {
                throw new BizException(ErrorCode.BAD_REQUEST, "archived 只能为 0 或 1");
            }
            upd.setArchived(request.getArchived());
            changed = true;
        }
        if (request.getModel() != null) {
            String model = request.getModel().trim();
            if (model.length() > 100) {
                throw new BizException(ErrorCode.BAD_REQUEST, "模型名不能超过 100 字");
            }
            upd.setModel(model);
            changed = true;
        }
        if (!changed) {
            throw new BizException(ErrorCode.BAD_REQUEST, "没有需要更新的字段");
        }
        upd.setUpdateTime(LocalDateTime.now());
        sessionMapper.updateById(upd);
        return SessionResponse.from(requireOwned(id, userId));
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "SESSION", action = "RENAME")
    public SessionResponse rename(Long id, Long userId, String title) {
        UpdateSessionRequest request = new UpdateSessionRequest();
        request.setTitle(title);
        return update(id, userId, request);
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "SESSION", action = "DELETE")
    public void delete(Long id, Long userId) {
        requireOwned(id, userId);
        sessionMapper.deleteById(id);
    }

    /**
     * 供 2 号写入消息后刷新会话更新时间与最近使用的模型，保证发言后会话排到最前。
     */
    public void touch(Long sessionId, String model) {
        ChatSession upd = new ChatSession();
        upd.setId(sessionId);
        upd.setUpdateTime(LocalDateTime.now());
        if (model != null && !model.isBlank()) {
            upd.setModel(model.trim());
        }
        sessionMapper.updateById(upd);
    }

    /**
     * 供 2 号在首条用户消息后自动摘要标题：仅当标题仍为默认「新对话」时更新，最多 20 字。
     */
    public void autoTitleIfDefault(Long sessionId, String content) {
        if (sessionId == null || content == null || content.isBlank()) {
            return;
        }
        ChatSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            return;
        }
        String currentTitle = session.getTitle();
        if (currentTitle != null && !currentTitle.isBlank() && !DEFAULT_TITLE.equals(currentTitle)) {
            return;
        }
        String title = content.replaceAll("\\s+", " ").trim();
        if (title.isEmpty()) {
            return;
        }
        if (title.length() > 20) {
            title = title.substring(0, 20);
        }
        ChatSession upd = new ChatSession();
        upd.setId(sessionId);
        upd.setTitle(title);
        upd.setUpdateTime(LocalDateTime.now());
        sessionMapper.updateById(upd);
    }

    private String normalizeTitle(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            if (fallback != null) {
                return fallback;
            }
            throw new BizException(ErrorCode.BAD_REQUEST, "标题不能为空");
        }
        String title = raw.trim();
        if (title.length() > MAX_TITLE_LENGTH) {
            throw new BizException(ErrorCode.BAD_REQUEST, "标题长度不能超过 " + MAX_TITLE_LENGTH + " 字");
        }
        return title;
    }
}
