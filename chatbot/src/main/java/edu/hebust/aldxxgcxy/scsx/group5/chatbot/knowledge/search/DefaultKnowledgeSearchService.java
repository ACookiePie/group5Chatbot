package edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.search;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.LikeEscape;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultKnowledgeSearchService implements KnowledgeSearchService {

    private final HerbSearchMapper herbSearchMapper;

    @Override
    public List<KnowledgeHit> search(String query, int topK) {
        String cleaned = cleanQuery(query);
        if (cleaned.isBlank()) {
            return List.of();
        }
        try {
            List<KnowledgeHit> hits = herbSearchMapper.fullTextSearch(cleaned, topK);
            if (hits != null && !hits.isEmpty()) {
                return hits;
            }
        } catch (Exception e) {
            log.warn("fulltext search failed, fallback to like: {}", e.getMessage());
        }
        try {
            List<KnowledgeHit> hits = herbSearchMapper.likeSearch(LikeEscape.escape(cleaned), topK);
            return hits == null ? List.of() : hits;
        } catch (Exception e) {
            log.warn("like search failed: {}", e.getMessage());
            return List.of();
        }
    }

    @Override
    public List<KnowledgeHit> getByIds(List<Long> ids) {
        List<KnowledgeHit> result = new ArrayList<>();
        if (ids == null) {
            return result;
        }
        for (Long id : ids) {
            if (id == null) {
                continue;
            }
            KnowledgeHit hit = herbSearchMapper.findEnabledById(id);
            if (hit != null) {
                result.add(hit);
            }
        }
        return result;
    }

    private String cleanQuery(String query) {
        if (query == null) {
            return "";
        }
        String original = query.trim();
        String cleaned = original.replaceAll("[\\p{Punct}\\s，。？！、；：“”‘’（）《》]", " ");
        cleaned = cleaned.replaceAll("请问|帮我|帮忙|一下|是什么|有什么|怎么|能不能|可以吗|吗|呢|的|了|和|与|我想|想查|查一下|查|看看|介绍", " ");
        cleaned = cleaned.trim().replaceAll("\\s+", " ");
        if (cleaned.isBlank()) {
            cleaned = original;
        }
        return cleaned.length() > 32 ? cleaned.substring(0, 32) : cleaned;
    }
}