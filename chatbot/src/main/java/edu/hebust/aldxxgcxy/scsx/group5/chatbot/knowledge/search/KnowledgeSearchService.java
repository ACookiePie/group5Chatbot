package edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.search;

import java.util.List;

public interface KnowledgeSearchService {

    List<KnowledgeHit> search(String query, int topK);

    List<KnowledgeHit> getByIds(List<Long> ids);
}