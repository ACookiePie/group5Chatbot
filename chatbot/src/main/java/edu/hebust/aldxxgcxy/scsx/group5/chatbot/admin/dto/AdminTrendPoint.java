package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto;

public record AdminTrendPoint(
        String date,
        long requestCount,
        long promptTokens,
        long completionTokens,
        long totalTokens
) {
}
