package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import org.springframework.ai.chat.model.ToolContext;

final class ToolContextSupport {

    private ToolContextSupport() {
    }

    static Long longValue(ToolContext toolContext, String key) {
        if (toolContext == null || toolContext.getContext() == null) {
            return null;
        }
        Object value = toolContext.getContext().get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    static Long requireUserId(ToolContext toolContext) {
        Long userId = longValue(toolContext, "userId");
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "缺少用户上下文，无法生成待确认提案");
        }
        return userId;
    }
}
