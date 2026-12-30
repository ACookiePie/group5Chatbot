package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.AppointmentRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.AppointmentResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.entity.Appointment;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.mapper.AppointmentMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.support.TextSupport;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.support.TimeSupport;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageQuery;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberBrief;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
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
    private final MemberService memberService;

    public PageResult<AppointmentResponse> search(LocalDate dateStart, LocalDate dateEnd, String status,
                                                  Long memberId, String memberName, long page, long size) {
        long p = PageQuery.normalizePage(page);
        long s = PageQuery.normalizeSize(size);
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
            List<Long> ids = memberService.findIdsByNameLike(memberName);
            if (ids.isEmpty()) {
                return PageResult.of(List.of(), 0, p, s);
            }
            wrapper.in(Appointment::getMemberId, ids);
        }
        wrapper.orderByDesc(Appointment::getAppointTime).orderByDesc(Appointment::getId);
        IPage<Appointment> result = appointmentMapper.selectPage(new Page<>(p, s), wrapper);
        List<Long> memberIds = result.getRecords().stream().map(Appointment::getMemberId).toList();
        Map<Long, String> names = memberService.namesByIdsIncludingDeleted(memberIds);
        List<AppointmentResponse> list = result.getRecords().stream()
                .map(appointment -> AppointmentResponse.from(appointment, names.get(appointment.getMemberId())))
                .toList();
        return PageResult.of(list, result.getTotal(), p, s);
    }

    public AppointmentResponse get(Long id) {
        Appointment appointment = require(id);
        return AppointmentResponse.from(appointment, requireMemberName(appointment.getMemberId()));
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
        MemberBrief member = memberService.requireBrief(request.getMemberId());
        String project = TextSupport.requireText(request.getProject(), "预约项目", 100);
        LocalDateTime appointTime = TimeSupport.parseDateTime(request.getAppointTime(), "预约时间");
        if (!appointTime.isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "预约时间不能早于当前时间");
        }
        String remark = TextSupport.optionalText(request.getRemark(), "备注", 500);
        LocalDateTime now = LocalDateTime.now();

        Appointment appointment = new Appointment();
        appointment.setMemberId(member.id());
        appointment.setMemberName(member.name());
        appointment.setProject(project);
        appointment.setAppointTime(appointTime);
        appointment.setStatus(STATUS_PENDING);
        appointment.setRemark(remark);
        appointment.setCreatedBy(operatorId);
        appointment.setCreateTime(now);
        appointment.setUpdateTime(now);
        appointmentMapper.insert(appointment);
        return AppointmentResponse.from(appointment, member.name());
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
        MemberBrief member = memberService.requireBrief(request.getMemberId());
        String project = TextSupport.requireText(request.getProject(), "预约项目", 100);
        LocalDateTime appointTime = TimeSupport.parseDateTime(request.getAppointTime(), "预约时间");
        if (!appointTime.equals(existing.getAppointTime()) && !appointTime.isAfter(LocalDateTime.now())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "预约时间不能早于当前时间");
        }
        String remark = TextSupport.optionalText(request.getRemark(), "备注", 500);

        int changed = appointmentMapper.update(null, Wrappers.<Appointment>lambdaUpdate()
                .eq(Appointment::getId, id)
                .in(Appointment::getStatus, STATUS_PENDING, STATUS_CONFIRMED)
                .set(Appointment::getMemberId, member.id())
                .set(Appointment::getMemberName, member.name())
                .set(Appointment::getProject, project)
                .set(Appointment::getAppointTime, appointTime)
                .set(Appointment::getRemark, remark)
                .set(Appointment::getUpdateTime, LocalDateTime.now()));
        if (changed == 0) {
            throw new BizException(ErrorCode.STATE_ERROR, "预约状态已变化或不可修改，请刷新后重试");
        }
        return AppointmentResponse.from(require(id), member.name());
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "APPOINTMENT", action = "UPDATE_STATUS")
    public AppointmentResponse updateStatus(Long id, String targetStatus) {
        Appointment existing = require(id);
        String target = normalizeStatus(targetStatus);
        assertTransition(existing.getStatus(), target);
        int changed = appointmentMapper.updateStatusIfCurrent(id, existing.getStatus(), target, LocalDateTime.now());
        if (changed == 0) {
            throw new BizException(ErrorCode.STATE_ERROR, "预约状态已变化，请刷新后重试");
        }
        Appointment updated = require(id);
        return AppointmentResponse.from(updated, requireMemberName(updated.getMemberId()));
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "APPOINTMENT", action = "DELETE")
    public void delete(Long id) {
        Appointment existing = require(id);
        if (STATUS_CONFIRMED.equals(existing.getStatus()) || STATUS_DONE.equals(existing.getStatus())) {
            throw new BizException(ErrorCode.STATE_ERROR, "已确认或已完成的预约不可删除，请先取消");
        }
        int deleted = appointmentMapper.delete(Wrappers.<Appointment>lambdaQuery()
                .eq(Appointment::getId, id)
                .in(Appointment::getStatus, STATUS_PENDING, STATUS_CANCELLED));
        if (deleted == 0) {
            throw new BizException(ErrorCode.STATE_ERROR, "预约状态已变化或不可删除，请刷新后重试");
        }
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

    private String requireMemberName(Long memberId) {
        return memberService.namesByIdsIncludingDeleted(List.of(memberId)).getOrDefault(memberId, "");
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
}
