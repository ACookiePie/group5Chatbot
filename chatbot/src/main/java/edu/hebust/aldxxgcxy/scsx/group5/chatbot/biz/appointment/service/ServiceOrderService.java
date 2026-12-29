package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.MemberBrief;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.ServiceOrderRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.ServiceOrderResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.entity.ServiceOrder;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.mapper.ServiceOrderMapper;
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
public class ServiceOrderService {

    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_DONE = "DONE";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> STATUSES = Set.of(STATUS_IN_PROGRESS, STATUS_DONE, STATUS_CANCELLED);

    /**
     * 状态机：进行中 → 已完成或已取消；已完成/已取消为终态。
     */
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            STATUS_IN_PROGRESS, Set.of(STATUS_DONE, STATUS_CANCELLED),
            STATUS_DONE, Set.of(),
            STATUS_CANCELLED, Set.of());

    private final ServiceOrderMapper serviceOrderMapper;
    private final MemberLookupService memberLookupService;

    public PageResult<ServiceOrderResponse> search(LocalDate dateStart, LocalDate dateEnd, String status,
                                                   Long memberId, String memberName, long page, long size) {
        long p = ChatSessionService.normalizePage(page);
        long s = ChatSessionService.normalizeSize(size);
        if (dateStart != null && dateEnd != null && dateStart.isAfter(dateEnd)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
        LambdaQueryWrapper<ServiceOrder> wrapper = new LambdaQueryWrapper<>();
        if (dateStart != null) {
            wrapper.ge(ServiceOrder::getStartTime, dateStart.atStartOfDay());
        }
        if (dateEnd != null) {
            wrapper.lt(ServiceOrder::getStartTime, dateEnd.plusDays(1).atStartOfDay());
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(ServiceOrder::getStatus, normalizeStatus(status));
        }
        if (memberId != null) {
            wrapper.eq(ServiceOrder::getMemberId, memberId);
        }
        if (memberName != null && !memberName.isBlank()) {
            List<Long> ids = memberLookupService.findIdsByNameLike(memberName);
            if (ids.isEmpty()) {
                return PageResult.of(List.of(), 0, p, s);
            }
            wrapper.in(ServiceOrder::getMemberId, ids);
        }
        wrapper.orderByDesc(ServiceOrder::getStartTime).orderByDesc(ServiceOrder::getId);
        IPage<ServiceOrder> result = serviceOrderMapper.selectPage(new Page<>(p, s), wrapper);
        List<Long> memberIds = result.getRecords().stream().map(ServiceOrder::getMemberId).toList();
        Map<Long, String> names = memberLookupService.namesByIds(memberIds);
        List<ServiceOrderResponse> list = result.getRecords().stream()
                .map(order -> ServiceOrderResponse.from(order, names.get(order.getMemberId())))
                .toList();
        return PageResult.of(list, result.getTotal(), p, s);
    }

    public ServiceOrderResponse get(Long id) {
        ServiceOrder order = require(id);
        String memberName = memberLookupService.namesByIds(List.of(order.getMemberId())).get(order.getMemberId());
        return ServiceOrderResponse.from(order, memberName);
    }

    public ServiceOrder require(Long id) {
        ServiceOrder order = id == null ? null : serviceOrderMapper.selectById(id);
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "服务单不存在");
        }
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "SERVICE_ORDER", action = "CREATE")
    public ServiceOrderResponse create(ServiceOrderRequest request, Long operatorId) {
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        MemberBrief member = memberLookupService.requireMember(request.getMemberId());
        String project = requireText(request.getProject(), "服务项目", 100);
        String serverName = requireText(request.getServerName(), "服务人", 50);
        LocalDateTime startTime = TimeSupport.parseDateTime(request.getStartTime(), "开始时间");
        String materialNote = normalizeNote(request.getMaterialNote());
        LocalDateTime now = LocalDateTime.now();

        ServiceOrder order = new ServiceOrder();
        order.setMemberId(member.getId());
        order.setProject(project);
        order.setServerName(serverName);
        order.setStartTime(startTime);
        order.setStatus(STATUS_IN_PROGRESS);
        order.setMaterialNote(materialNote);
        order.setCreatedBy(operatorId);
        order.setCreateTime(now);
        order.setUpdateTime(now);
        serviceOrderMapper.insert(order);
        return ServiceOrderResponse.from(order, member.getName());
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "SERVICE_ORDER", action = "UPDATE")
    public ServiceOrderResponse update(Long id, ServiceOrderRequest request) {
        ServiceOrder existing = require(id);
        if (!STATUS_IN_PROGRESS.equals(existing.getStatus())) {
            throw new BizException(ErrorCode.STATE_ERROR, "已完成或已取消的服务单不可修改");
        }
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        MemberBrief member = memberLookupService.requireMember(request.getMemberId());
        String project = requireText(request.getProject(), "服务项目", 100);
        String serverName = requireText(request.getServerName(), "服务人", 50);
        LocalDateTime startTime = TimeSupport.parseDateTime(request.getStartTime(), "开始时间");
        String materialNote = normalizeNote(request.getMaterialNote());

        ServiceOrder upd = new ServiceOrder();
        upd.setId(id);
        upd.setMemberId(member.getId());
        upd.setProject(project);
        upd.setServerName(serverName);
        upd.setStartTime(startTime);
        upd.setMaterialNote(materialNote);
        upd.setUpdateTime(LocalDateTime.now());
        serviceOrderMapper.updateById(upd);
        return ServiceOrderResponse.from(require(id), member.getName());
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "SERVICE_ORDER", action = "UPDATE_STATUS")
    public ServiceOrderResponse updateStatus(Long id, String targetStatus) {
        ServiceOrder existing = require(id);
        String target = normalizeStatus(targetStatus);
        assertTransition(existing.getStatus(), target);
        ServiceOrder upd = new ServiceOrder();
        upd.setId(id);
        upd.setStatus(target);
        upd.setUpdateTime(LocalDateTime.now());
        serviceOrderMapper.updateById(upd);
        String memberName = memberLookupService.namesByIds(List.of(existing.getMemberId())).get(existing.getMemberId());
        return ServiceOrderResponse.from(require(id), memberName);
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "SERVICE_ORDER", action = "DELETE")
    public void delete(Long id) {
        ServiceOrder existing = require(id);
        if (STATUS_IN_PROGRESS.equals(existing.getStatus())) {
            throw new BizException(ErrorCode.STATE_ERROR, "进行中的服务单不可删除，请先完成或取消");
        }
        serviceOrderMapper.deleteById(id);
    }

    public void assertTransition(String from, String target) {
        if (from == null || !STATUSES.contains(from)) {
            throw new BizException(ErrorCode.STATE_ERROR, "服务单当前状态异常: " + from);
        }
        if (from.equals(target)) {
            throw new BizException(ErrorCode.STATE_ERROR, "服务单已是 " + target + " 状态");
        }
        if (!TRANSITIONS.getOrDefault(from, Set.of()).contains(target)) {
            throw new BizException(ErrorCode.STATE_ERROR, "服务单状态不能从 " + from + " 转为 " + target);
        }
    }

    public static String normalizeStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "状态不能为空");
        }
        String status = raw.trim().toUpperCase();
        if (!STATUSES.contains(status)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "非法服务单状态: " + raw);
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

    private static String normalizeNote(String raw) {
        String note = raw == null ? "" : raw.trim();
        if (note.length() > 500) {
            throw new BizException(ErrorCode.BAD_REQUEST, "耗材备注不能超过 500 字");
        }
        return note;
    }
}
