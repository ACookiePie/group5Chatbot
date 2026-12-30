package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.entity.ChatMessage;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatMessageService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelConfig;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.ModelParams;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.util.MimeTypeUtils;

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

        List<Message> byDefault = builder.build(1L, 1L, config(null, null), "", List.of());
        assertEquals(3, byDefault.size());
        assertTrue(byDefault.get(0) instanceof UserMessage);
        assertEquals("c".repeat(2000), ((UserMessage) byDefault.get(0)).getText());
        assertEquals("e".repeat(2000), ((UserMessage) byDefault.get(2)).getText());

        List<Message> smallWindow = builder.build(1L, 1L, config(3000, null), "", List.of());
        assertEquals(1, smallWindow.size());
        assertTrue(smallWindow.get(0) instanceof UserMessage);
        assertEquals("e".repeat(2000), ((UserMessage) smallWindow.get(0)).getText());
    }

    @Test
    void historyBudgetSubtractsMaxTokensPromptAndToolsWithMinimumFloor() {
        assertEquals(6000, ChatContextBuilder.historyBudget(null, null, "", List.of()));
        assertEquals(6000, ChatContextBuilder.historyBudget(0, null, "", List.of()));
        assertEquals(4096 - 1024 - 4, ChatContextBuilder.historyBudget(4096, 1024, "", List.of()));
        assertEquals(4096 - 1024 - 204,
                ChatContextBuilder.historyBudget(4096, 1024, "a".repeat(300), List.of()));
        assertEquals(256, ChatContextBuilder.historyBudget(4096, 4096, "", List.of()));

        ToolCallback tool = tool("queryInventory", "d".repeat(300), "{}");
        int withTool = ChatContextBuilder.historyBudget(4096, 1024, "", List.of(tool));
        assertTrue(withTool < 4096 - 1024 - 4, "工具定义应计入预留");
    }

    @Test
    void skipsErrorAndAbortedAssistantMessages() {
        List<ChatMessage> messages = List.of(
                message(1, "user", "问题", "success"),
                message(2, "assistant", "失败的部分回答", "error"),
                message(3, "assistant", "中止的部分回答", "aborted"),
                message(4, "assistant", "完整回答", "success"));
        List<Message> result = builder(messages).build(1L, 1L, config(null, null), "", List.of());

        assertEquals(2, result.size());
        assertTrue(result.get(0) instanceof UserMessage);
        assertEquals("问题", ((UserMessage) result.get(0)).getText());
        assertTrue(result.get(1) instanceof AssistantMessage);
        assertEquals("完整回答", ((AssistantMessage) result.get(1)).getText());
    }

    @Test
    void keepsImagesOnlyForLatestTwoUserMessagesAndPassesRemainingBudget() {
        List<ChatMessage> messages = List.of(
                message(1, "user", "旧问题1", "success", "u1"),
                message(2, "assistant", "回答1", "success"),
                message(3, "user", "旧问题2", "success", "u2"),
                message(4, "assistant", "回答2", "success"),
                message(5, "user", "最新问题", "success", "u3"));
        List<List<String>> loadedUrls = new ArrayList<>();
        List<Integer> maxCounts = new ArrayList<>();
        ChatContextBuilder builder = builder(messages, (userId, urls, maxImages, maxBytes) -> {
            loadedUrls.add(urls);
            maxCounts.add(maxImages);
            return new ChatImageService.LoadedImages(List.of(media()), 1024);
        });

        List<Message> result = builder.build(1L, 1L, config(null, null), "", List.of());

        assertEquals(5, result.size());
        assertTrue(((UserMessage) result.get(0)).getMedia().isEmpty());
        assertFalse(((UserMessage) result.get(2)).getMedia().isEmpty());
        assertFalse(((UserMessage) result.get(4)).getMedia().isEmpty());
        assertEquals(List.of(List.of("u2"), List.of("u3")), loadedUrls);
        assertEquals(List.of(4, 3), maxCounts);
    }

    private static ChatMessage message(long id, String role, String content, String status) {
        return message(id, role, content, status, null);
    }

    private static ChatMessage message(long id, String role, String content, String status, String imageUrls) {
        ChatMessage message = new ChatMessage();
        message.setId(id);
        message.setRole(role);
        message.setContent(content);
        message.setStatus(status);
        message.setImageUrls(imageUrls);
        message.setSessionId(1L);
        message.setUserId(1L);
        return message;
    }

    private static ModelConfig config(Integer contextWindow, Integer maxTokens) {
        return new ModelConfig("https://example.invalid/v1", "k", "qwen-plus",
                new ModelParams(null, maxTokens, null, contextWindow));
    }

    private static Media media() {
        return Media.builder().mimeType(MimeTypeUtils.IMAGE_PNG).data(new byte[] {1}).build();
    }

    private static ToolCallback tool(String name, String description, String schema) {
        ToolDefinition definition = ToolDefinition.builder()
                .name(name)
                .description(description)
                .inputSchema(schema)
                .build();
        return new ToolCallback() {
            @Override
            public ToolDefinition getToolDefinition() {
                return definition;
            }

            @Override
            public String call(String toolInput) {
                return "";
            }
        };
    }

    private interface ImageLoader {
        ChatImageService.LoadedImages load(Long userId, List<String> urls, int maxImages, long maxBytes);
    }

    private static ChatContextBuilder builder(List<ChatMessage> messages) {
        return builder(messages, (userId, urls, maxImages, maxBytes) ->
                new ChatImageService.LoadedImages(List.of(), 0));
    }

    private static ChatContextBuilder builder(List<ChatMessage> messages, ImageLoader loader) {
        ChatMessageService messageService = new ChatMessageService(null, null) {
            @Override
            public List<ChatMessage> listRecent(Long sessionId, int limit) {
                return messages;
            }
        };
        ChatImageService imageService = new ChatImageService(null) {
            @Override
            public List<String> parseStoredUrls(String json) {
                return json == null || json.isBlank() ? List.of() : List.of(json.split(","));
            }

            @Override
            public LoadedImages loadWithin(Long userId, List<String> urls, int maxImages, long maxBytes) {
                return loader.load(userId, urls, maxImages, maxBytes);
            }
        };
        return new ChatContextBuilder(messageService, imageService);
    }
}
