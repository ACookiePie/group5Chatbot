package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

public record ModelConfig(String baseUrl, String apiKey, String model, ModelParams params) {

    public ModelConfig(String baseUrl, String apiKey, String model) {
        this(baseUrl, apiKey, model, null);
    }
}