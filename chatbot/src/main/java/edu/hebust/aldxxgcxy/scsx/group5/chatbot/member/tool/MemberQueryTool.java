package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.AiTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.crypto.MaskUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@AiTool
@RequiredArgsConstructor
public class MemberQueryTool {

    private final MemberService memberService;
    private final UserMapper userMapper;

    @Tool(name = "queryMembers",
            description = "仅管理员可用。按姓名、手机号、标签、备注或会员等级查询会员档案，只读不写库，最多返回 10 条。"
                    + "手机号会脱敏后返回。")
    public String queryMembers(
            @ToolParam(description = "会员姓名、手机号、标签或备注关键字，可为空") String keyword,
            @ToolParam(description = "会员等级，例如 金卡、普通；可为空") String level,
            @ToolParam(description = "返回条数，1-10，默认 10") Integer limit,
            ToolContext toolContext
    ) {
        Long userId = currentUserId(toolContext);
        UserEntity user = userId == null ? null : userMapper.selectById(userId);
        if (user == null || !"admin".equalsIgnoreCase(user.getRole()) || user.getStatus() == null
                || user.getStatus() != 1) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可查询会员档案");
        }
        int safeLimit = Math.min(Math.max(limit == null ? 10 : limit, 1), 10);
        List<MemberEntity> members = memberService.searchForTool(keyword, level, safeLimit);
        List<Map<String, Object>> items = new ArrayList<>();
        for (MemberEntity member : members) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", member.getId());
            item.put("name", member.getName());
            item.put("phone", MaskUtil.maskPhone(member.getPhone()));
            item.put("gender", member.getGender());
            item.put("age", member.getAge());
            item.put("level", member.getLevel());
            item.put("tags", MemberResponse.splitTags(member.getTags()));
            items.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", items.size());
        result.put("items", items);
        result.put("note", items.isEmpty()
                ? "未找到匹配的会员档案，请如实告知用户，不要编造数据。"
                : "以上为脱敏后的只读查询结果，请勿推断或补全未返回的隐私信息。");
        return JsonUtil.toJson(result);
    }

    public String queryMembers(String keyword, Integer limit, ToolContext toolContext) {
        return queryMembers(keyword, null, limit, toolContext);
    }

    private static Long currentUserId(ToolContext toolContext) {
        if (toolContext == null || toolContext.getContext() == null) {
            return null;
        }
        Object value = toolContext.getContext().get(ToolRegistry.CTX_USER_ID);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
