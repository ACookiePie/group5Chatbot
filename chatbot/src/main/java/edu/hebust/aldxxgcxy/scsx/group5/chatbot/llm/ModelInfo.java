package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ModelInfo(String name, String label, Boolean vision, Boolean tools,
                        String alias, Boolean enabled, Double temperature, Integer maxTokens,
                        String reasoningEffort, Integer contextWindow) {

    public ModelInfo(String name, String label, boolean vision, boolean tools) {
        this(name, label, vision, tools, null, null, null, null, null, null);
    }

    public boolean enabledOrDefault() {
        return enabled == null || enabled;
    }

    public String displayAlias() {
        return alias == null ? "" : alias.trim();
    }

    public ModelParams toParams() {
        return new ModelParams(temperature, maxTokens, reasoningEffort, contextWindow);
    }
}