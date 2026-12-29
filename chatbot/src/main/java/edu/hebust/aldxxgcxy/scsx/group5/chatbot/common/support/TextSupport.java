package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.support;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;

public final class TextSupport {

    private TextSupport() {
    }

    public static String requireText(String raw, String label, int maxLength) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "不能为空");
        }
        String value = raw.trim();
        if (value.length() > maxLength) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "不能超过 " + maxLength + " 字");
        }
        return value;
    }

    public static String optionalText(String raw, String label, int maxLength) {
        String value = raw == null ? "" : raw.trim();
        if (value.length() > maxLength) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "不能超过 " + maxLength + " 字");
        }
        return value;
    }
}
