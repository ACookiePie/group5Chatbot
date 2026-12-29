package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.AppointmentRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.AppointmentResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.MemberBrief;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.entity.Appointment;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.mapper.AppointmentMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.support.TimeSupport;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.chat.session.service.ChatSessionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AppointmentService {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_CONFIRMED = "CONFIRMED";
    public static final String STATUS_DONE = "DONE";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> STATUSES = Set.of(STATUS_PENDING, STATUS_CONFIRMED, STATUS_DONE, STATUS_CANCELLED);

    /**
     * 状态机：待确认 → 已确认 → 已完成；任意未完成状态可转已取消；已完成/已取消为终态。
     */
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            STATUS_PENDING, Set.of(STATUS_CONFIRMED, STATUS_CANCELLED),
            STATUS_CONFIRMED, Set.of(STATUS_DONE, STATUS_CANCELLED),
            STATUS_DONE, Set.of(),
            STATUS_CANCELLED, Set.of());

    private final AppointmentMapper appointmentMapper;
    private final MemberLookupService memberLookupService;

    public PageResult<AppointmentResponse> search(LocalDate dateStart, LocalDate dateEnd, String status,
                                                  Long memberId, String memberName, long page, long size) {
        long p = ChatSessionService.normalizePage(page);
        long s = ChatSessionService.normalizeSize(size);
        if (dateStart != null && dateEnd != null && dateStart.isAfter(dateEnd)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
        LambdaQueryWrapper<Appointment> wrapper = new LambdaQueryWrapper<>();
        if (dateStart != null) {
            wrapper.ge(Appointment::getAppointTime, dateStart.atStartOfDay());
        }
        if (dateEnd != null) {
            wrapper.lt(Appointment::getAppointTime, dateEnd.plusDays(1).atStartOfDay());
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(Appointment::getStatus, normalizeStatus(status));
        }
        if (memberId != null) {
            wrapper.eq(Appointment::getMemberId, memberId);
        }
        if (memberName != null && !memberName.isBlank()) {
            wrapper.like(Appointment::getMemberName, ChatSessionService.escapeLike(memberName.trim()));
        }
        wrapper.orderByDesc(Appointment::getAppointTime).orderByDesc(Appointment::getId);
        IPage<Appointment> result = appointmentMapper.selectPage(new Page<>(p, s), wrapper);
        List<AppointmentResponse> list = result.getRecords().stream().map(AppointmentResponse::from).toList();
        return PageResult.of(list, result.getTotal(), p, s);
    }

    public AppointmentResponse get(Long id) {
        return AppointmentResponse.from(require(id));
    }

    public Appointment require(Long id) {
        Appointment appointment = id == null ? null : appointmentMapper.selectById(id);
        if (appointment == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "预约不存在");
        }
        return appointment;
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "APPOINTMENT", action = "CREATE")
    public AppointmentResponse create(AppointmentRequest request, Long operatorId) {
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        MemberBrief member = memberLookupService.requireMember(request.getMemberId());
        String project = requireText(request.getProject(), "预约项目", 100);
        LocalDateTime appointTime = TimeSupport.parseDateTime(request.getAppointTime(), "预约时间");
        if (!appointTime.isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "预约时间不能早于当前时间");
        }
        String remark = normalizeRemark(request.getRemark());
        LocalDateTime now = LocalDateTime.now();

        Appointment appointment = new Appointment();
        appointment.setMemberId(member.getId());
        appointment.setMemberName(member.getName());
        appointment.setProject(project);
        appointment.setAppointTime(appointTime);
        appointment.setStatus(STATUS_PENDING);
        appointment.setRemark(remark);
        appointment.setCreatedBy(operatorId);
        appointment.setCreateTime(now);
        appointment.setUpdateTime(now);
        appointmentMapper.insert(appointment);
        return AppointmentResponse.from(appointment);
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "APPOINTMENT", action = "UPDATE")
    public AppointmentResponse update(Long id, AppointmentRequest request) {
        Appointment existing = require(id);
        if (STATUS_DONE.equals(existing.getStatus()) || STATUS_CANCELLED.equals(existing.getStatus())) {
            throw new BizException(ErrorCode.STATE_ERROR, "已完成或已取消的预约不可修改");
        }
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        MemberBrief member = memberLookupService.requireMember(request.getMemberId());
        String project = requireText(request.getProject(), "预约项目", 100);
        LocalDateTime appointTime = TimeSupport.parseDateTime(request.getAppointTime(), "预约时间");
        if (!appointTime.equals(existing.getAppointTime()) && !appointTime.isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "预约时间不能早于当前时间");
        }
        String remark = normalizeRemark(request.getRemark());

        Appointment upd = new Appointment();
        upd.setId(id);
        upd.setMemberId(member.getId());
        upd.setMemberName(member.getName());
        upd.setProject(project);
        upd.setAppointTime(appointTime);
        upd.setRemark(remark);
        upd.setUpdateTime(LocalDateTime.now());
        appointmentMapper.updateById(upd);
        return AppointmentResponse.from(require(id));
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "APPOINTMENT", action = "UPDATE_STATUS")
    public AppointmentResponse updateStatus(Long id, String targetStatus) {
        Appointment existing = require(id);
        String target = normalizeStatus(targetStatus);
        assertTransition(existing.getStatus(), target);
        Appointment upd = new Appointment();
        upd.setId(id);
        upd.setStatus(target);
        upd.setUpdateTime(LocalDateTime.now());
        appointmentMapper.updateById(upd);
        return AppointmentResponse.from(require(id));
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "APPOINTMENT", action = "DELETE")
    public void delete(Long id) {
        Appointment existing = require(id);
        if (STATUS_CONFIRMED.equals(existing.getStatus()) || STATUS_DONE.equals(existing.getStatus())) {
            throw new BizException(ErrorCode.STATE_ERROR, "已确认或已完成的预约不可删除，请先取消");
        }
        appointmentMapper.deleteById(id);
    }

    public void assertTransition(String from, String target) {
        if (from == null || !STATUSES.contains(from)) {
            throw new BizException(ErrorCode.STATE_ERROR, "预约当前状态异常: " + from);
        }
        if (from.equals(target)) {
            throw new BizException(ErrorCode.STATE_ERROR, "预约已是 " + target + " 状态");
        }
        if (!TRANSITIONS.getOrDefault(from, Set.of()).contains(target)) {
            throw new BizException(ErrorCode.STATE_ERROR, "预约状态不能从 " + from + " 转为 " + target);
        }
    }

    public static String normalizeStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "状态不能为空");
        }
        String status = raw.trim().toUpperCase();
        if (!STATUSES.contains(status)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "非法预约状态: " + raw);
        }
        return status;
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

    private static String normalizeRemark(String raw) {
        String remark = raw == null ? "" : raw.trim();
        if (remark.length() > 500) {
            throw new BizException(ErrorCode.BAD_REQUEST, "备注不能超过 500 字");
        }
        return remark;
    }
}
