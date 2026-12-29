package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto;

public record AdminStatsOverview(
        long userCount,
        long sessionCount,
        long messageCount,
        long totalTokens,
        long memberCount,
        long lowInventoryCount
) {
}
