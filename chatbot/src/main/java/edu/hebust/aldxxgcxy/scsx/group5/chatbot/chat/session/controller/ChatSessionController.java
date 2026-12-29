package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto.CreateSessionRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto.MessageResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto.RenameSessionRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto.SessionResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.dto.UpdateSessionRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatMessageService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatSessionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class ChatSessionController {

    private final ChatSessionService sessionService;
    private final ChatMessageService messageService;

    @GetMapping
    public R<PageResult<SessionResponse>> list(
            @CurrentUser LoginUser user,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer archived,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return R.ok(sessionService.list(user.userId(), keyword, archived, page, size));
    }

    @PostMapping
    public R<SessionResponse> create(
            @CurrentUser LoginUser user,
            @Valid @RequestBody(required = false) CreateSessionRequest request) {
        return R.ok(sessionService.create(user.userId(), request));
    }

    @GetMapping("/{id}")
    public R<SessionResponse> get(@CurrentUser LoginUser user, @PathVariable Long id) {
        return R.ok(sessionService.get(id, user.userId()));
    }

    @PutMapping("/{id}")
    public R<SessionResponse> update(
            @CurrentUser LoginUser user,
            @PathVariable Long id,
            @Valid @RequestBody UpdateSessionRequest request) {
        return R.ok(sessionService.update(id, user.userId(), request));
    }

    @PutMapping("/{id}/rename")
    public R<SessionResponse> rename(
            @CurrentUser LoginUser user,
            @PathVariable Long id,
            @Valid @RequestBody RenameSessionRequest request) {
        return R.ok(sessionService.rename(id, user.userId(), request.getTitle()));
    }

    @DeleteMapping("/{id}")
    public R<Void> delete(@CurrentUser LoginUser user, @PathVariable Long id) {
        sessionService.delete(id, user.userId());
        return R.ok();
    }

    @GetMapping("/{id}/messages")
    public R<PageResult<MessageResponse>> messages(
            @CurrentUser LoginUser user,
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(defaultValue = "false") boolean includeSuperseded) {
        return R.ok(messageService.listHistory(id, user.userId(), page, size, includeSuperseded));
    }
}
