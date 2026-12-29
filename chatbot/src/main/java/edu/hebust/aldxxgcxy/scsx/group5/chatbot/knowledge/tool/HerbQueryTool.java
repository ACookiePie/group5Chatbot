package edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.AiTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.search.KnowledgeHit;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.knowledge.search.KnowledgeSearchService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

@AiTool
@RequiredArgsConstructor
public class HerbQueryTool {

    private final KnowledgeSearchService knowledgeSearchService;

    @Tool(name = "queryHerbKnowledge",
            description = "查询门店中药知识库条目，按中药名称或别名匹配。只读，不写库。"
                    + "返回名称、别名、分类、功效、注意事项、禁忌、来源出处，最多 5 条。")
    public String queryHerbKnowledge(
            @ToolParam(description = "中药名称或别名关键字，例如 黄芪") String keyword) {
        List<KnowledgeHit> hits = knowledgeSearchService.search(keyword, 5);
        List<Map<String, Object>> items = new ArrayList<>();
        for (KnowledgeHit hit : hits) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", hit.getName());
            item.put("alias", hit.getAlias());
            item.put("category", hit.getCategory());
            item.put("effects", hit.getEffects());
            item.put("notes", hit.getNotes());
            item.put("contraindication", hit.getContraindication());
            item.put("source", hit.getSource());
            items.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", items.size());
        result.put("items", items);
        result.put("note", items.isEmpty()
                ? "知识库暂未收录该条目，请如实告知用户，不要凭记忆补充。"
                : "只可依据以上条目内容作答，并说明来源。");
        return JsonUtil.toJson(result);
    }
}