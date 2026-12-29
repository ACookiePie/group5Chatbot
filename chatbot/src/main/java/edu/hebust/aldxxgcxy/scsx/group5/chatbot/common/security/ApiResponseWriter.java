package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class ApiResponseWriter {

    private ApiResponseWriter() {
    }

    static void write(HttpServletResponse response, ErrorCode error) throws IOException {
        response.setStatus(error.httpStatus().value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"code\":" + error.code()
                + ",\"message\":\"" + escape(error.message()) + "\",\"data\":null}");
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
