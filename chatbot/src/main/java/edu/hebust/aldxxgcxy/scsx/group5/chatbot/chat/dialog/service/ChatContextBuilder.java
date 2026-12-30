package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatMessage;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatMessageService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelConfig;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelParams;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.stereotype.Service;

/** 数据库是对话唯一真源：每轮显式组装最近 20 条且估算不超过预算 token 的历史消息。 */
@Service
@RequiredArgsConstructor
public class ChatContextBuilder {

    private static final int MAX_HISTORY = 20;
    private static final int DEFAULT_HISTORY_TOKENS = 6000;
    private static final int MIN_HISTORY_TOKENS = 256;
    private static final int MAX_IMAGE_MESSAGES = 2;
    private static final int MAX_HISTORY_IMAGES = 4;
    private static final long MAX_HISTORY_IMAGE_BYTES = 10L * 1024 * 1024;

    private final ChatMessageService messageService;
    private final ChatImageService imageService;

    /**
     * 历史 token 预算 = contextWindow - maxTokens - 系统提示估算 - 工具定义估算；
     * 未配置 contextWindow 时回退默认 6000，扣减后保留最小可用值。
     */
    static int historyBudget(Integer contextWindow, Integer maxTokens, String systemPrompt,
                             List<ToolCallback> toolCallbacks) {
        if (contextWindow == null || contextWindow <= 0) {
            return DEFAULT_HISTORY_TOKENS;
        }
        int reserve = 0;
        if (maxTokens != null && maxTokens > 0) {
            reserve += maxTokens;
        }
        reserve += estimateText(systemPrompt) + 4;
        if (toolCallbacks != null) {
            for (ToolCallback callback : toolCallbacks) {
                if (callback == null) {
                    continue;
                }
                ToolDefinition definition = callback.getToolDefinition();
                if (definition == null) {
                    continue;
                }
                reserve += estimateText(definition.name()) + estimateText(definition.description())
                        + estimateText(definition.inputSchema()) + 16;
            }
        }
        return Math.max(MIN_HISTORY_TOKENS, contextWindow - reserve);
    }

    public List<Message> build(Long sessionId, Long userId, ModelConfig config, String systemPrompt,
                               List<ToolCallback> toolCallbacks) {
        ModelParams params = config == null ? null : config.params();
        Integer contextWindow = params == null ? null : params.contextWindow();
        Integer maxTokens = params == null ? null : params.maxTokens();
        int tokenLimit = historyBudget(contextWindow, maxTokens, systemPrompt, toolCallbacks);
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
        boolean[] withImages = selectImageMessages(kept);
        int remainingImages = MAX_HISTORY_IMAGES;
        long remainingBytes = MAX_HISTORY_IMAGE_BYTES;
        List<Message> result = new ArrayList<>();
        for (int i = 0; i < kept.size(); i++) {
            ChatMessage message = kept.get(i);
            if ("user".equals(message.getRole())) {
                List<String> urls = imageService.parseStoredUrls(message.getImageUrls());
                List<Media> media = List.of();
                if (withImages[i] && !urls.isEmpty() && remainingImages > 0 && remainingBytes > 0) {
                    ChatImageService.LoadedImages loaded =
                            imageService.loadWithin(userId, urls, remainingImages, remainingBytes);
                    media = loaded.media();
                    remainingImages -= media.size();
                    remainingBytes -= loaded.bytes();
                }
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

    /** 只保留最近 MAX_IMAGE_MESSAGES 条带图用户消息的图片，其余历史降级为纯文本。 */
    private boolean[] selectImageMessages(List<ChatMessage> kept) {
        boolean[] allowed = new boolean[kept.size()];
        int selected = 0;
        for (int i = kept.size() - 1; i >= 0 && selected < MAX_IMAGE_MESSAGES; i--) {
            ChatMessage message = kept.get(i);
            if (!"user".equals(message.getRole())) {
                continue;
            }
            if (!imageService.parseStoredUrls(message.getImageUrls()).isEmpty()) {
                allowed[i] = true;
                selected++;
            }
        }
        return allowed;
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
        int images = imageService.parseStoredUrls(message.getImageUrls()).size();
        return estimateText(text) + 4 + images * 300;
    }

    private static int estimateText(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return (int) Math.ceil(text.length() / 1.5d);
    }
}
