package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.LikeEscape;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.search.HerbSearchMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.search.KnowledgeHit;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.search.KnowledgeSearchService;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class HerbSearchIntegrationTest {

    private static final String QUERY_CHAR = "龘";

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private HerbSearchMapper herbSearchMapper;
    @Autowired
    private KnowledgeSearchService knowledgeSearchService;

    @Test
    void likeFallbackEscapesWildcardsAndRanksNameThenAlias() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        long effectsId = insertHerb("测试功效" + suffix, "", QUERY_CHAR + "功效");
        long nameId = insertHerb(QUERY_CHAR + "名药材" + suffix, "", "");
        long aliasId = insertHerb("测试别名" + suffix, QUERY_CHAR + "别名", "");
        Set<Long> ours = Set.of(effectsId, nameId, aliasId);

        List<KnowledgeHit> hits = herbSearchMapper.likeSearch(LikeEscape.escape(QUERY_CHAR), 10);
        List<Long> ordered = hits.stream()
                .map(KnowledgeHit::getKnowledgeId)
                .filter(ours::contains)
                .collect(Collectors.toList());
        assertEquals(List.of(nameId, aliasId, effectsId), ordered);

        List<Long> wildcardHits = knowledgeSearchService.search("%", 50).stream()
                .map(KnowledgeHit::getKnowledgeId)
                .toList();
        assertFalse(wildcardHits.stream().anyMatch(ours::contains));
        List<Long> underscoreHits = knowledgeSearchService.search("_", 50).stream()
                .map(KnowledgeHit::getKnowledgeId)
                .toList();
        assertFalse(underscoreHits.stream().anyMatch(ours::contains));
        assertTrue(ours.size() == 3);
    }

    private long insertHerb(String name, String alias, String effects) {
        jdbcTemplate.update("INSERT INTO herb_knowledge (name, alias, category, effects, notes, "
                        + "contraindication, source, status, deleted, create_by, create_time, update_time) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, 1, 0, 1, NOW(), NOW())",
                name, alias, "补虚药", effects, "", "", "测试");
        return jdbcTemplate.queryForObject(
                "SELECT id FROM herb_knowledge WHERE name = ?", Long.class, name);
    }
}
