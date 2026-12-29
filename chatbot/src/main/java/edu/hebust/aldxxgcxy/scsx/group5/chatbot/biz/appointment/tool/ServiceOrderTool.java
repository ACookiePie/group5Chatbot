package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.AiTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.payload.CreateServiceOrderPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.support.TextSupport;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.support.TimeSupport;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberBrief;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

@AiTool
@RequiredArgsConstructor
public class ServiceOrderTool {

    private final MemberService memberService;
    private final PendingActionService pendingActionService;

    @Tool(name = "proposeCreateServiceOrder",
            description = "生成新增服务单的待确认提案，不直接写库，需用户确认后才创建服务单。"
                    + "会员优先传 memberId；没有 memberId 时可传唯一匹配的 memberName（同名会员会返回候选，需让用户确认后改传 memberId）。"
                    + "开始时间支持 yyyy-MM-dd HH:mm:ss 或 ISO 本地时间 yyyy-MM-ddTHH:mm:ss（不接受时区后缀），可为空则取当前时间。"
                    + "返回 actionId 与状态 PROPOSED。")
    public String proposeCreateServiceOrder(
            @ToolParam(description = "会员 id，可为空；与 memberName 至少提供一个，优先使用") Long memberId,
            @ToolParam(description = "会员姓名，例如 李明；memberId 为空时必填且需唯一匹配") String memberName,
            @ToolParam(description = "服务项目，例如 艾灸调理") String project,
            @ToolParam(description = "服务人，例如 王药师") String serverName,
            @ToolParam(description = "开始时间 yyyy-MM-dd HH:mm:ss 或 yyyy-MM-ddTHH:mm:ss（不带时区），可为空") String startTime,
            @ToolParam(description = "耗材备注，可为空") String materialNote,
            ToolContext toolContext) {
        Long userId = ToolContextSupport.requireUserId(toolContext);
        MemberBrief member = ToolContextSupport.requireMember(memberService, memberId, memberName);
        String projectText = TextSupport.requireText(project, "服务项目", 100);
        String serverText = TextSupport.requireText(serverName, "服务人", 50);
        LocalDateTime time = startTime == null || startTime.isBlank()
                ? LocalDateTime.now().withNano(0)
                : TimeSupport.parseDateTime(startTime, "开始时间");
        String noteText = TextSupport.optionalText(materialNote, "耗材备注", 500);
        String formattedTime = TimeSupport.formatDateTime(time);

        CreateServiceOrderPayload payload = new CreateServiceOrderPayload();
        payload.setMemberId(member.id());
        payload.setMemberName(member.name());
        payload.setProject(projectText);
        payload.setServerName(serverText);
        payload.setStartTime(formattedTime);
        payload.setMaterialNote(noteText);

        List<Map<String, String>> preview = new ArrayList<>();
        preview.add(field("会员", member.name()));
        preview.add(field("服务项目", projectText));
        preview.add(field("服务人", serverText));
        preview.add(field("开始时间", formattedTime));
        preview.add(field("耗材备注", noteText.isEmpty() ? "无" : noteText));

        PendingAction action = pendingActionService.propose(new PendingActionService.ProposeCommand(
                userId,
                ToolContextSupport.longValue(toolContext, ToolRegistry.CTX_SESSION_ID),
                ToolContextSupport.longValue(toolContext, ToolRegistry.CTX_MESSAGE_ID),
                "proposeCreateServiceOrder",
                "CREATE_SERVICE_ORDER",
                "新增服务单",
                JsonUtil.toJson(payload),
                JsonUtil.toJson(preview)));
        return JsonUtil.toJson(Map.of("actionId", action.getId(), "status", action.getStatus()));
    }

    private static Map<String, String> field(String label, String value) {
        Map<String, String> item = new LinkedHashMap<>();
        item.put("label", label);
        item.put("value", value == null ? "" : value);
        return item;
    }
}
