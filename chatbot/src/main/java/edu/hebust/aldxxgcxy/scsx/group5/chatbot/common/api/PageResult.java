package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.api;

import java.util.List;

public record PageResult<T>(List<T> items, long total, long page, long size, long pages) {

    public static <T> PageResult<T> of(List<T> items, long total, long page, long size, long pages) {
        return new PageResult<>(List.copyOf(items), total, page, size, pages);
    }
}
