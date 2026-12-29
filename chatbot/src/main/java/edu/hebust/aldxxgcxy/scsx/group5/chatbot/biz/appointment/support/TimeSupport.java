package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.support;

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
        try {
            return LocalDateTime.parse(text.trim(), FMT);
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, fieldLabel + "格式应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    public static String formatDateTime(LocalDateTime time) {
        return time == null ? null : FMT.format(time);
    }
}
