package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ToolCallLogger {

    private final ToolCallLogMapper toolCallLogMapper;

    public void record(Long userId, Long sessionId, Long messageId, String toolName, String args,
                       String result, boolean success, String errorMsg, long durationMs) {
        try {
            ToolCallLog row = new ToolCallLog();
            row.setUserId(userId);
            row.setSessionId(sessionId);
            row.setMessageId(messageId);
            row.setToolName(toolName);
            row.setArgsMasked(truncate(MaskUtil.maskJson(args), 500));
            row.setResultSummary(truncate(MaskUtil.maskJson(result), 500));
            row.setSuccess(success ? 1 : 0);
            row.setErrorMsg(truncate(MaskUtil.maskJson(errorMsg), 500));
            row.setDurationMs(durationMs);
            row.setCreateTime(LocalDateTime.now());
            toolCallLogMapper.insert(row);
        } catch (Exception e) {
            log.warn("tool call log save failed: {}", e.getMessage());
        }
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }
}