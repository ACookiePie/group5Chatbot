package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

public record ModelParams(Double temperature, Integer maxTokens, String reasoningEffort, Integer contextWindow) {
}