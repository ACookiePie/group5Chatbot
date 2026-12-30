package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web;

public final class InputText {
    private InputText() {}

    // Match the browser's trim() without changing whitespace inside the text.
    private static boolean space(char ch) {
        return Character.isSpaceChar(ch) || (ch >= 9 && ch <= 13) || ch == 0xFEFF;
    }

    public static String clean(String text) {
        if (text == null) return null;
        int start = 0, end = text.length();
        while (start < end && space(text.charAt(start))) start++;
        while (end > start && space(text.charAt(end - 1))) end--;
        return text.substring(start, end);
    }
}
