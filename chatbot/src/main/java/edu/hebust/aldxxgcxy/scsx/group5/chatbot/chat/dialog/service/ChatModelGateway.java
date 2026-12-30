package edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.dialog.service;

import reactor.core.publisher.Flux;

public interface ChatModelGateway {

    Flux<ChatGatewayChunk> stream(ChatGatewayRequest request);
}
