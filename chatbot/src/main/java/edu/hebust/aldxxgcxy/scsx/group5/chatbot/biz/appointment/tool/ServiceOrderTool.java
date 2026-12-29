package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.AiTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.MemberBrief;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.payload.CreateServiceOrderPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service.MemberLookupService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.support.TimeSupport;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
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

    private final MemberLookupService memberLookupService;
    private final PendingActionService pendingActionService;

    @Tool(name = "proposeCreateServiceOrder",
            description = "生成新增服务单的待确认提案，不直接写库，需用户确认后才创建服务单。"
                    + "参数：会员姓名（必须已存在于会员档案）、服务项目、服务人、开始时间（yyyy-MM-dd HH:mm:ss，可为空则取当前时间）、耗材备注（可为空）。"
                    + "返回 actionId 与状态 PROPOSED。")
    public String proposeCreateServiceOrder(
            @ToolParam(description = "会员姓名，例如 李明") String memberName,
            @ToolParam(description = "服务项目，例如 艾灸调理") String project,
            @ToolParam(description = "服务人，例如 王药师") String serverName,
            @ToolParam(description = "开始时间 yyyy-MM-dd HH:mm:ss，可为空") String startTime,
            @ToolParam(description = "耗材备注，可为空") String materialNote,
            ToolContext toolContext) {
        Long userId = ToolContextSupport.requireUserId(toolContext);
        MemberBrief member = memberLookupService.requireUniqueByName(memberName);
        String projectText = requireText(project, "服务项目", 100);
        String serverText = requireText(serverName, "服务人", 50);
        LocalDateTime time = startTime == null || startTime.isBlank()
                ? LocalDateTime.now().withNano(0)
                : TimeSupport.parseDateTime(startTime, "开始时间");
        String noteText = materialNote == null ? "" : materialNote.trim();
        if (noteText.length() > 500) {
            throw new BizException(ErrorCode.BAD_REQUEST, "耗材备注不能超过 500 字");
        }
        String formattedTime = TimeSupport.formatDateTime(time);

        CreateServiceOrderPayload payload = new CreateServiceOrderPayload();
        payload.setMemberId(member.getId());
        payload.setMemberName(member.getName());
        payload.setProject(projectText);
        payload.setServerName(serverText);
        payload.setStartTime(formattedTime);
        payload.setMaterialNote(noteText);

        List<Map<String, String>> preview = new ArrayList<>();
        preview.add(field("会员", member.getName()));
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

    private static String requireText(String raw, String label, int maxLength) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "不能为空");
        }
        String value = raw.trim();
        if (value.length() > maxLength) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "不能超过 " + maxLength + " 字");
        }
        return value;
    }

    private static Map<String, String> field(String label, String value) {
        Map<String, String> item = new LinkedHashMap<>();
        item.put("label", label);
        item.put("value", value == null ? "" : value);
        return item;
    }
}
