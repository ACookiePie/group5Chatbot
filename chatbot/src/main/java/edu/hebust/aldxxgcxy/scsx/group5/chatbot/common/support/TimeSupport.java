package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.support;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class TimeSupport {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private TimeSupport() {
    }

    public static LocalDateTime parseDateTime(String text, String fieldLabel) {
        if (text == null || text.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, fieldLabel + "不能为空");
        }
        String value = text.trim();
        try {
            return LocalDateTime.parse(value, FMT);
        } catch (DateTimeParseException ignored) {
            // 兼容前端或模型传入的 ISO 本地时间（yyyy-MM-ddTHH:mm[:ss]），不接受时区后缀。
            try {
                return LocalDateTime.parse(value);
            } catch (DateTimeParseException e) {
                throw new BizException(ErrorCode.BAD_REQUEST,
                        fieldLabel + "格式应为 yyyy-MM-dd HH:mm:ss 或 yyyy-MM-ddTHH:mm:ss");
            }
        }
    }

    public static String formatDateTime(LocalDateTime time) {
        return time == null ? null : FMT.format(time);
    }
}
