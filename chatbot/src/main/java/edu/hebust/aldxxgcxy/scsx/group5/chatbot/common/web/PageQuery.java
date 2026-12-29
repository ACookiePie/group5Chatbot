package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web;

public final class PageQuery {

    public static final long DEFAULT_SIZE = 20;
    public static final long MAX_SIZE = 100;

    private PageQuery() {
    }

    public static long normalizePage(long page) {
        return page < 1 ? 1 : page;
    }

    public static long normalizeSize(long size) {
        if (size < 1) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }
}
