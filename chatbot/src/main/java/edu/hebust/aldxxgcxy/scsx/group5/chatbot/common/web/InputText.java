package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web;

import java.util.regex.Pattern;

public final class InputText {
    private InputText() {}

    private static final Pattern EDGE = Pattern.compile("^[\\p{Zs}\\uFEFF\\t-\\r]+|[\\p{Zs}\\uFEFF\\t-\\r]+$");

    public static String clean(String text) {
        return text == null ? null : EDGE.matcher(text).replaceAll("");
    }
}