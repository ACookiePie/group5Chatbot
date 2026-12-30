package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web;

import java.util.List;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
public final class JsonUtil {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private JsonUtil() {
    }

    public static String toJson(Object obj) {
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            log.warn("json serialize failed: {}", e.getMessage());
            return "{}";
        }
    }

    public static <T> T parse(String json, Class<T> type) {
        try {
            return MAPPER.readValue(json, type);
        } catch (Exception e) {
            log.warn("json parse failed: {}", e.getMessage());
            return null;
        }
    }

    public static <T> List<T> parseList(String json, TypeReference<List<T>> type) {
        try {
            return MAPPER.readValue(json, type);
        } catch (Exception e) {
            log.warn("json parse list failed: {}", e.getMessage());
            return List.of();
        }
    }

    public static <T> List<T> parseListStrict(String json, TypeReference<List<T>> type) {
        return MAPPER.readValue(json, type);
    }
}