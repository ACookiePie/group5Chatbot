package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.tool;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.AiTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.AppointmentResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.MemberBrief;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.payload.CreateAppointmentPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.payload.UpdateAppointmentStatusPayload;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.entity.Appointment;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service.AppointmentService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service.MemberLookupService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.support.TimeSupport;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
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
public class AppointmentQueryTool {

    private final AppointmentService appointmentService;
    private final MemberLookupService memberLookupService;
    private final PendingActionService pendingActionService;

    @Tool(name = "queryAppointment",
            description = "查询门店预约记录，只读不写库。可按日期范围（yyyy-MM-dd，可为空）、"
                    + "状态（PENDING待确认/CONFIRMED已确认/DONE已完成/CANCELLED已取消，可为空）、"
                    + "会员姓名（可为空）筛选，最多返回 10 条。"
                    + "返回预约 id、会员姓名、预约项目、预约时间、状态、备注。")
    public String queryAppointment(
            @ToolParam(description = "开始日期 yyyy-MM-dd，可为空") String dateStart,
            @ToolParam(description = "结束日期 yyyy-MM-dd，可为空") String dateEnd,
            @ToolParam(description = "状态 PENDING/CONFIRMED/DONE/CANCELLED，可为空") String status,
            @ToolParam(description = "会员姓名关键字，可为空") String memberName) {
        LocalDate start = parseDate(dateStart, "开始日期");
        LocalDate end = parseDate(dateEnd, "结束日期");
        if (start != null && end != null && start.isAfter(end)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
        String normalizedStatus = status == null || status.isBlank() ? null : AppointmentService.normalizeStatus(status);
        PageResult<AppointmentResponse> page = appointmentService.search(
                start, end, normalizedStatus, null, memberName, 1, 10);
        List<Map<String, Object>> items = new ArrayList<>();
        for (AppointmentResponse item : page.getList()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", item.getId());
            row.put("memberName", item.getMemberName());
            row.put("project", item.getProject());
            row.put("appointTime", item.getAppointTime());
            row.put("status", item.getStatus());
            row.put("remark", item.getRemark());
            items.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", items.size());
        result.put("items", items);
        result.put("note", items.isEmpty()
                ? "未查到符合条件的预约，请如实告知用户，不要编造数据。"
                : "以上为只读查询结果，请按返回内容如实回答。");
        return JsonUtil.toJson(result);
    }

    @Tool(name = "proposeCreateAppointment",
            description = "生成新增预约的待确认提案，不直接写库，需用户确认后才创建预约。"
                    + "参数：会员姓名（必须已存在于会员档案）、预约项目、预约时间（yyyy-MM-dd HH:mm:ss，需晚于当前时间）、备注（可为空）。"
                    + "返回 actionId 与状态 PROPOSED。")
    public String proposeCreateAppointment(
            @ToolParam(description = "会员姓名，例如 李明") String memberName,
            @ToolParam(description = "预约项目，例如 艾灸调理") String project,
            @ToolParam(description = "预约时间 yyyy-MM-dd HH:mm:ss") String appointTime,
            @ToolParam(description = "备注，可为空") String remark,
            ToolContext toolContext) {
        Long userId = ToolContextSupport.requireUserId(toolContext);
        MemberBrief member = memberLookupService.requireUniqueByName(memberName);
        String projectText = requireText(project, "预约项目", 100);
        LocalDateTime time = TimeSupport.parseDateTime(appointTime, "预约时间");
        if (!time.isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "预约时间不能早于当前时间");
        }
        String remarkText = remark == null ? "" : remark.trim();
        if (remarkText.length() > 500) {
            throw new BizException(ErrorCode.BAD_REQUEST, "备注不能超过 500 字");
        }
        String formattedTime = TimeSupport.formatDateTime(time);

        CreateAppointmentPayload payload = new CreateAppointmentPayload();
        payload.setMemberId(member.getId());
        payload.setMemberName(member.getName());
        payload.setProject(projectText);
        payload.setAppointTime(formattedTime);
        payload.setRemark(remarkText);

        List<Map<String, String>> preview = new ArrayList<>();
        preview.add(field("会员", member.getName()));
        preview.add(field("预约项目", projectText));
        preview.add(field("预约时间", formattedTime));
        preview.add(field("备注", remarkText.isEmpty() ? "无" : remarkText));

        PendingAction action = pendingActionService.propose(new PendingActionService.ProposeCommand(
                userId,
                ToolContextSupport.longValue(toolContext, ToolRegistry.CTX_SESSION_ID),
                ToolContextSupport.longValue(toolContext, ToolRegistry.CTX_MESSAGE_ID),
                "proposeCreateAppointment",
                "CREATE_APPOINTMENT",
                "新增预约",
                JsonUtil.toJson(payload),
                JsonUtil.toJson(preview)));
        return JsonUtil.toJson(Map.of("actionId", action.getId(), "status", action.getStatus()));
    }

    @Tool(name = "proposeUpdateAppointmentStatus",
            description = "生成修改预约状态的待确认提案，不直接写库，需用户确认后才生效。"
                    + "参数：预约 id、目标状态（CONFIRMED已确认/DONE已完成/CANCELLED已取消）。"
                    + "只能按待确认→已确认→已完成、未完成→已取消的规则流转。返回 actionId 与状态 PROPOSED。")
    public String proposeUpdateAppointmentStatus(
            @ToolParam(description = "预约 id") Long appointmentId,
            @ToolParam(description = "目标状态 CONFIRMED/DONE/CANCELLED") String status,
            ToolContext toolContext) {
        Long userId = ToolContextSupport.requireUserId(toolContext);
        Appointment existing = appointmentService.require(appointmentId);
        String target = AppointmentService.normalizeStatus(status);
        appointmentService.assertTransition(existing.getStatus(), target);

        UpdateAppointmentStatusPayload payload = new UpdateAppointmentStatusPayload();
        payload.setAppointmentId(existing.getId());
        payload.setTargetStatus(target);

        List<Map<String, String>> preview = new ArrayList<>();
        preview.add(field("预约ID", String.valueOf(existing.getId())));
        preview.add(field("会员", existing.getMemberName()));
        preview.add(field("预约项目", existing.getProject()));
        preview.add(field("当前状态", existing.getStatus()));
        preview.add(field("目标状态", target));

        PendingAction action = pendingActionService.propose(new PendingActionService.ProposeCommand(
                userId,
                ToolContextSupport.longValue(toolContext, ToolRegistry.CTX_SESSION_ID),
                ToolContextSupport.longValue(toolContext, ToolRegistry.CTX_MESSAGE_ID),
                "proposeUpdateAppointmentStatus",
                "UPDATE_APPOINTMENT_STATUS",
                "修改预约状态",
                JsonUtil.toJson(payload),
                JsonUtil.toJson(preview)));
        return JsonUtil.toJson(Map.of("actionId", action.getId(), "status", action.getStatus()));
    }

    private static LocalDate parseDate(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "格式应为 yyyy-MM-dd");
        }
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
