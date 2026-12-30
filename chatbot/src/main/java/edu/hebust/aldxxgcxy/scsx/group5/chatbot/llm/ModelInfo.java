package edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ModelInfo(String name, String label, Boolean vision, Boolean tools) {
}