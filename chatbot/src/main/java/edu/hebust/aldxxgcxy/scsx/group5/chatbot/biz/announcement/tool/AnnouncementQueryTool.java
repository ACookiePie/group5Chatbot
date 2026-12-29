package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.announcement.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.AiTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

@AiTool
@RequiredArgsConstructor
public class AnnouncementQueryTool {

    private static final int MAX_CONTENT_CHARS = 200;

    private final AnnouncementSearchMapper announcementSearchMapper;

    @Tool(name = "queryAnnouncement",
            description = "查询门店公告，按标题或正文关键词匹配。只读，不写库。"
                    + "只返回发布中且在有效期内的公告，置顶优先，最多 5 条，正文截取前 200 字。")
    public String queryAnnouncement(
            @ToolParam(description = "关键词，可为空，例如 营业时间") String keyword) {
        String cleaned = keyword == null ? "" : keyword.trim();
        List<AnnouncementBrief> rows = announcementSearchMapper.searchVisible(cleaned, 5);
        List<Map<String, Object>> items = new ArrayList<>();
        for (AnnouncementBrief row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.getId());
            item.put("title", row.getTitle());
            item.put("content", truncate(row.getContent()));
            item.put("pinned", row.getPinned() != null && row.getPinned() == 1);
            item.put("startTime", row.getStartTime());
            item.put("endTime", row.getEndTime());
            items.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", items.size());
        result.put("items", items);
        result.put("note", items.isEmpty()
                ? "没有查到发布中的公告，请如实告知用户，不要编造公告内容。"
                : "以上为门店发布中的公告，请依据内容如实回答。");
        return JsonUtil.toJson(result);
    }

    private String truncate(String content) {
        if (content == null) {
            return "";
        }
        return content.length() > MAX_CONTENT_CHARS ? content.substring(0, MAX_CONTENT_CHARS) + "…" : content;
    }
}