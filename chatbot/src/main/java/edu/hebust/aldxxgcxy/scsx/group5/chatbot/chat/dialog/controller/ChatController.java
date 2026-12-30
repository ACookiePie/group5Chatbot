package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.controller;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.dto.ChatRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.dto.EditRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.dto.RegenerateRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service.ChatStreamService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.ratelimit.RateLimit;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.CurrentUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class ChatController {

    private static final MediaType TEXT_EVENT_STREAM_UTF8 =
            new MediaType("text", "event-stream", StandardCharsets.UTF_8);
    private final ChatStreamService chatStreamService;

    @PostMapping("/{id}/chat")
    @RateLimit("chat")
    public ResponseEntity<SseEmitter> chat(@CurrentUser LoginUser user, @PathVariable Long id,
                                           @RequestBody(required = false) ChatRequest request) {
        return sse(chatStreamService.startChat(user.userId(), id, request));
    }

    @PostMapping("/{id}/regenerate")
    @RateLimit("chat")
    public ResponseEntity<SseEmitter> regenerate(@CurrentUser LoginUser user, @PathVariable Long id,
                                                 @RequestBody(required = false) RegenerateRequest request) {
        return sse(chatStreamService.startRegenerate(user.userId(), id, request));
    }

    @PostMapping("/{id}/edit")
    @RateLimit("chat")
    public ResponseEntity<SseEmitter> edit(@CurrentUser LoginUser user, @PathVariable Long id,
                                           @RequestBody(required = false) EditRequest request) {
        return sse(chatStreamService.startEdit(user.userId(), id, request));
    }

    private static ResponseEntity<SseEmitter> sse(SseEmitter emitter) {
        return ResponseEntity.ok()
                .contentType(TEXT_EVENT_STREAM_UTF8)
                .cacheControl(CacheControl.noCache())
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }
}
