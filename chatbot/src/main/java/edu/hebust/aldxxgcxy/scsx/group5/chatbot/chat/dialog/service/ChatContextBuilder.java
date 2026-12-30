package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatMessage;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatMessageService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.stereotype.Service;

/** 数据库是对话唯一真源：每轮显式组装最近 20 条且估算不超过上限 token 的历史消息。 */
@Service
@RequiredArgsConstructor
public class ChatContextBuilder {

    private static final int MAX_HISTORY = 20;
    private static final int DEFAULT_TOKEN_LIMIT = 6000;
    private final ChatMessageService messageService;
    private final ChatImageService imageService;

    public List<Message> build(Long sessionId, Long userId) {
        return build(sessionId, userId, null);
    }

    /**
     * @param contextWindow 模型配置的上下文窗口上限；为空或非正数时回退到默认 6000 token 估算上限
     */
    public List<Message> build(Long sessionId, Long userId, Integer contextWindow) {
        int tokenLimit = contextWindow != null && contextWindow > 0 ? contextWindow : DEFAULT_TOKEN_LIMIT;
        List<ChatMessage> recent = messageService.listRecent(sessionId, MAX_HISTORY);
        List<ChatMessage> kept = new ArrayList<>();
        int tokens = 0;
        for (int i = recent.size() - 1; i >= 0; i--) {
            ChatMessage message = recent.get(i);
            if (!isConversational(message)) {
                continue;
            }
            int estimate = estimate(message);
            if (!kept.isEmpty() && tokens + estimate > tokenLimit) {
                break;
            }
            kept.add(message);
            tokens += estimate;
        }
        Collections.reverse(kept);
        // 裁剪后若首条是助手消息，说明其对应的用户消息已被裁掉，丢弃避免孤立上下文。
        while (!kept.isEmpty() && !"user".equals(kept.get(0).getRole())) {
            kept.remove(0);
        }
        List<Message> result = new ArrayList<>();
        for (ChatMessage message : kept) {
            if ("user".equals(message.getRole())) {
                List<String> urls = imageService.parseStoredUrls(message.getImageUrls());
                List<Media> media = imageService.load(userId, urls, false);
                UserMessage.Builder builder = UserMessage.builder()
                        .text(message.getContent() == null ? "" : message.getContent());
                if (!media.isEmpty()) {
                    builder.media(media);
                }
                result.add(builder.build());
            } else {
                result.add(new AssistantMessage(message.getContent()));
            }
        }
        return result;
    }

    private boolean isConversational(ChatMessage message) {
        if (message == null) {
            return false;
        }
        if ("user".equals(message.getRole())) {
            boolean hasText = message.getContent() != null && !message.getContent().isBlank();
            List<String> urls = imageService.parseStoredUrls(message.getImageUrls());
            return hasText || !urls.isEmpty();
        }
        return "assistant".equals(message.getRole())
                && message.getContent() != null && !message.getContent().isBlank()
                && "success".equals(message.getStatus());
    }

    private int estimate(ChatMessage message) {
        String text = message.getContent() == null ? "" : message.getContent();
        int textTokens = (int) Math.ceil(text.length() / 1.5d);
        int images = imageService.parseStoredUrls(message.getImageUrls()).size();
        return textTokens + 4 + images * 300;
    }
}
