package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;

class ToolCallLoggingTest {

    @Test
    void toolCallLoggerMasksPhoneInErrorMessage() {
        ToolCallLogMapper mapper = mock(ToolCallLogMapper.class);
        ToolCallLogger logger = new ToolCallLogger(mapper);

        logger.record(7L, 1L, 2L, "query", "{}", null, false, "失败 13812345678", 10);

        ArgumentCaptor<ToolCallLog> row = ArgumentCaptor.forClass(ToolCallLog.class);
        verify(mapper).insert(row.capture());
        assertTrue(row.getValue().getErrorMsg().contains("138****5678"));
        assertFalse(row.getValue().getErrorMsg().contains("13812345678"));
    }

    @Test
    void loggingCallbackMasksBizMessageAndHidesUnexpectedDetails() {
        ToolCallLogger logger = mock(ToolCallLogger.class);
        ToolCallback delegate = mock(ToolCallback.class);
        ToolCallback failing = mock(ToolCallback.class);
        ToolDefinition definition = mock(ToolDefinition.class);
        ToolMetadata metadata = mock(ToolMetadata.class);
        when(definition.name()).thenReturn("query");
        when(delegate.getToolDefinition()).thenReturn(definition);
        when(delegate.getToolMetadata()).thenReturn(metadata);
        when(failing.getToolDefinition()).thenReturn(definition);
        when(failing.getToolMetadata()).thenReturn(metadata);
        when(delegate.call(anyString())).thenThrow(
                new BizException(ErrorCode.BAD_REQUEST, "手机号 13812345678 不合法"));
        when(failing.call(anyString())).thenThrow(new IllegalStateException("SQL 13812345678 failed"));

        LoggingToolCallback callback = new LoggingToolCallback(delegate, logger);
        String bizResult = callback.call("{}");
        assertTrue(bizResult.contains("138****5678"), bizResult);
        assertFalse(bizResult.contains("13812345678"), bizResult);
        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(logger).record(any(), any(), any(), anyString(), anyString(), any(), anyBoolean(),
                error.capture(), anyLong());
        assertFalse(error.getValue().contains("13812345678"), error.getValue());

        LoggingToolCallback failingCallback = new LoggingToolCallback(failing, logger);
        String unexpected = failingCallback.call("{}");
        assertFalse(unexpected.contains("13812345678"), unexpected);
        assertFalse(unexpected.contains("SQL"), unexpected);
        assertEquals("工具执行失败，请稍后重试。请如实告知用户查询失败，不要编造数据。", unexpected);
    }
}
