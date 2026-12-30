package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatUsageLogger {

    private final JdbcTemplate jdbcTemplate;

    /** 每次模型调用结束在 finally 语义下写入一条 usage_log，失败不影响对话结果。 */
    public void record(Long userId, Long sessionId, Long messageId, String model, int promptTokens,
                       int completionTokens, long latencyMs, String status, String errorMsg) {
        try {
            int prompt = Math.max(0, promptTokens);
            int completion = Math.max(0, completionTokens);
            int latency = (int) Math.min(Integer.MAX_VALUE, Math.max(0, latencyMs));
            jdbcTemplate.update(
                    "INSERT INTO usage_log (user_id, session_id, message_id, model, prompt_tokens, "
                            + "completion_tokens, total_tokens, latency_ms, status, error_msg, request_type, create_time) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    userId, sessionId, messageId, model == null ? "" : model, prompt, completion,
                    prompt + completion, latency, status, truncate(errorMsg, 500), "chat", LocalDateTime.now());
        } catch (Exception e) {
            log.warn("usage_log save failed: {}", e.getMessage());
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }
}
