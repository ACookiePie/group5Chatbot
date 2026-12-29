package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

public record ModelConfig(String baseUrl, String apiKey, String model, ModelParams params, boolean personal) {
    public ModelConfig(String baseUrl, String apiKey, String model, ModelParams params) {
        this(baseUrl, apiKey, model, params, false);
    }

    public ModelConfig(String baseUrl, String apiKey, String model) {
        this(baseUrl, apiKey, model, null);
    }
}