package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatMessage;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatMessageService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;

class ChatContextBuilderTest {

    @Test
    void trimsByDefaultBudgetAndUsesConfiguredContextWindow() {
        List<ChatMessage> messages = List.of(
                message(1, "user", "a".repeat(2000), "success"),
                message(2, "assistant", "b".repeat(2000), "success"),
                message(3, "user", "c".repeat(2000), "success"),
                message(4, "assistant", "d".repeat(2000), "success"),
                message(5, "user", "e".repeat(2000), "success"));
        ChatContextBuilder builder = builder(messages);

        List<Message> byDefault = builder.build(1L, 1L);
        assertEquals(3, byDefault.size());
        assertTrue(byDefault.get(0) instanceof UserMessage);
        assertEquals("c".repeat(2000), ((UserMessage) byDefault.get(0)).getText());
        assertEquals("e".repeat(2000), ((UserMessage) byDefault.get(2)).getText());

        List<Message> smallWindow = builder.build(1L, 1L, 3000);
        assertEquals(1, smallWindow.size());
        assertTrue(smallWindow.get(0) instanceof UserMessage);
        assertEquals("e".repeat(2000), ((UserMessage) smallWindow.get(0)).getText());
    }

    @Test
    void skipsErrorAndAbortedAssistantMessages() {
        List<ChatMessage> messages = List.of(
                message(1, "user", "问题", "success"),
                message(2, "assistant", "失败的部分回答", "error"),
                message(3, "assistant", "中止的部分回答", "aborted"),
                message(4, "assistant", "完整回答", "success"));
        List<Message> result = builder(messages).build(1L, 1L);

        assertEquals(2, result.size());
        assertTrue(result.get(0) instanceof UserMessage);
        assertEquals("问题", ((UserMessage) result.get(0)).getText());
        assertTrue(result.get(1) instanceof AssistantMessage);
        assertEquals("完整回答", ((AssistantMessage) result.get(1)).getText());
    }

    private static ChatMessage message(long id, String role, String content, String status) {
        ChatMessage message = new ChatMessage();
        message.setId(id);
        message.setRole(role);
        message.setContent(content);
        message.setStatus(status);
        message.setSessionId(1L);
        message.setUserId(1L);
        return message;
    }

    private static ChatContextBuilder builder(List<ChatMessage> messages) {
        ChatMessageService messageService = new ChatMessageService(null, null) {
            @Override
            public List<ChatMessage> listRecent(Long sessionId, int limit) {
                return messages;
            }
        };
        ChatImageService imageService = new ChatImageService(null) {
            @Override
            public List<String> parseStoredUrls(String json) {
                return List.of();
            }

            @Override
            public List<Media> load(Long userId, List<String> urls, boolean strict) {
                return List.of();
            }
        };
        return new ChatContextBuilder(messageService, imageService);
    }
}