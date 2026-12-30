package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MaskUtil {

    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(1[3-9]\\d)\\d{4}(\\d{4})(?!\\d)");
    private static final Pattern SECRET_FIELD = Pattern.compile(
            "\"((?:old|new|current)?password|passwd|apiKey|api_key|key|token|secret)\"\\s*:\\s*\"(?:[^\"\\\\]|\\\\.)*\"",
            Pattern.CASE_INSENSITIVE);

    private MaskUtil() {
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    public static String maskSecret(String secret) {
        if (secret == null || secret.length() <= 4) {
            return "****";
        }
        return "****" + secret.substring(secret.length() - 4);
    }

    public static String maskJson(String json) {
        if (json == null || json.isEmpty()) {
            return json;
        }
        String masked = SECRET_FIELD.matcher(json).replaceAll("\"$1\":\"***\"");
        Matcher matcher = PHONE.matcher(masked);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(sb, matcher.group(1) + "****" + matcher.group(2));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}