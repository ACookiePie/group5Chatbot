package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.ServiceOrderRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.dto.ServiceOrderResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.entity.ServiceOrder;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.appointment.mapper.ServiceOrderMapper;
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
    private final MemberService memberService;

    public PageResult<ServiceOrderResponse> search(LocalDate dateStart, LocalDate dateEnd, String status,
                                                   Long memberId, String memberName, long page, long size) {
        long p = PageQuery.normalizePage(page);
        long s = PageQuery.normalizeSize(size);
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
            List<Long> ids = memberService.findIdsByNameLike(memberName);
            if (ids.isEmpty()) {
                return PageResult.of(List.of(), 0, p, s);
            }
            wrapper.in(ServiceOrder::getMemberId, ids);
        }
        wrapper.orderByDesc(ServiceOrder::getStartTime).orderByDesc(ServiceOrder::getId);
        IPage<ServiceOrder> result = serviceOrderMapper.selectPage(new Page<>(p, s), wrapper);
        List<Long> memberIds = result.getRecords().stream().map(ServiceOrder::getMemberId).toList();
        Map<Long, String> names = memberService.namesByIdsIncludingDeleted(memberIds);
        List<ServiceOrderResponse> list = result.getRecords().stream()
                .map(order -> ServiceOrderResponse.from(order, names.get(order.getMemberId())))
                .toList();
        return PageResult.of(list, result.getTotal(), p, s);
    }

    public ServiceOrderResponse get(Long id) {
        ServiceOrder order = require(id);
        String memberName = requireMemberName(order.getMemberId());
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
        MemberBrief member = memberService.requireBrief(request.getMemberId());
        String project = TextSupport.requireText(request.getProject(), "服务项目", 100);
        String serverName = TextSupport.requireText(request.getServerName(), "服务人", 50);
        LocalDateTime startTime = TimeSupport.parseDateTime(request.getStartTime(), "开始时间");
        String materialNote = TextSupport.optionalText(request.getMaterialNote(), "耗材备注", 500);
        LocalDateTime now = LocalDateTime.now();

        ServiceOrder order = new ServiceOrder();
        order.setMemberId(member.id());
        order.setProject(project);
        order.setServerName(serverName);
        order.setStartTime(startTime);
        order.setStatus(STATUS_IN_PROGRESS);
        order.setMaterialNote(materialNote);
        order.setCreatedBy(operatorId);
        order.setCreateTime(now);
        order.setUpdateTime(now);
        serviceOrderMapper.insert(order);
        return ServiceOrderResponse.from(order, member.name());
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
        MemberBrief member = memberService.requireBrief(request.getMemberId());
        String project = TextSupport.requireText(request.getProject(), "服务项目", 100);
        String serverName = TextSupport.requireText(request.getServerName(), "服务人", 50);
        LocalDateTime startTime = TimeSupport.parseDateTime(request.getStartTime(), "开始时间");
        String materialNote = TextSupport.optionalText(request.getMaterialNote(), "耗材备注", 500);

        int changed = serviceOrderMapper.update(null, Wrappers.<ServiceOrder>lambdaUpdate()
                .eq(ServiceOrder::getId, id)
                .eq(ServiceOrder::getStatus, STATUS_IN_PROGRESS)
                .set(ServiceOrder::getMemberId, member.id())
                .set(ServiceOrder::getProject, project)
                .set(ServiceOrder::getServerName, serverName)
                .set(ServiceOrder::getStartTime, startTime)
                .set(ServiceOrder::getMaterialNote, materialNote)
                .set(ServiceOrder::getUpdateTime, LocalDateTime.now()));
        if (changed == 0) {
            throw new BizException(ErrorCode.STATE_ERROR, "服务单状态已变化或不可修改，请刷新后重试");
        }
        return ServiceOrderResponse.from(require(id), member.name());
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "SERVICE_ORDER", action = "UPDATE_STATUS")
    public ServiceOrderResponse updateStatus(Long id, String targetStatus) {
        ServiceOrder existing = require(id);
        String target = normalizeStatus(targetStatus);
        assertTransition(existing.getStatus(), target);
        int changed = serviceOrderMapper.updateStatusIfCurrent(id, existing.getStatus(), target, LocalDateTime.now());
        if (changed == 0) {
            throw new BizException(ErrorCode.STATE_ERROR, "服务单状态已变化，请刷新后重试");
        }
        String memberName = requireMemberName(existing.getMemberId());
        return ServiceOrderResponse.from(require(id), memberName);
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "SERVICE_ORDER", action = "DELETE")
    public void delete(Long id) {
        ServiceOrder existing = require(id);
        if (STATUS_IN_PROGRESS.equals(existing.getStatus())) {
            throw new BizException(ErrorCode.STATE_ERROR, "进行中的服务单不可删除，请先完成或取消");
        }
        int deleted = serviceOrderMapper.delete(Wrappers.<ServiceOrder>lambdaQuery()
                .eq(ServiceOrder::getId, id)
                .in(ServiceOrder::getStatus, STATUS_DONE, STATUS_CANCELLED));
        if (deleted == 0) {
            throw new BizException(ErrorCode.STATE_ERROR, "服务单状态已变化或不可删除，请刷新后重试");
        }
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

    private String requireMemberName(Long memberId) {
        return memberService.namesByIdsIncludingDeleted(List.of(memberId)).getOrDefault(memberId, "");
    }
}
