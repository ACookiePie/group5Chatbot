package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web;

/**
 * 配合 SQL 中的 ESCAPE '!' 使用，按字面匹配 %、_ 与 !。
 */
public final class LikeEscape {

    public static final char ESCAPE_CHAR = '!';
    public static final String ESCAPE_SQL = "ESCAPE '!'";

    private LikeEscape() {
    }

    public static String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return value
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }
}
