package edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.search;

import lombok.Data;

@Data
public class KnowledgeHit {

    private Long knowledgeId;
    private String name;
    private String alias;
    private String category;
    private String effects;
    private String notes;
    private String contraindication;
    private String source;
    private Double score;
}