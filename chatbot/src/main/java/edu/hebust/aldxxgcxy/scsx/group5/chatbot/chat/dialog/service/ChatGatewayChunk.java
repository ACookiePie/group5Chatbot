package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

/** 网关只暴露上层需要的文本增量和 token 用量，屏蔽供应商 SDK 差异。 */
public record ChatGatewayChunk(String content, Integer promptTokens, Integer completionTokens) {
}
