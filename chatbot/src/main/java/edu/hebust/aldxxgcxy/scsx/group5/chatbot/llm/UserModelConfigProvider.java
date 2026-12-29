package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

public interface UserModelConfigProvider {

    ModelConfig load(Long userId);

    default ModelConfig load(Long userId, String requestedModel) { return load(userId); }
}
