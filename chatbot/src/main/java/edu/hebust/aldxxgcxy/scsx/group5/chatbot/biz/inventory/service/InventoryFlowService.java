package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.InventoryFlowRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.InventoryFlowResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.entity.InventoryFlow;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.entity.InventoryItem;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.mapper.InventoryFlowMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.mapper.InventoryItemMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.support.QuantityUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InventoryFlowService {

    public static final String TYPE_IN = "IN";
    public static final String TYPE_OUT = "OUT";
    public static final String TYPE_ADJUST = "ADJUST";
    public static final Set<String> TYPES = Set.of(TYPE_IN, TYPE_OUT, TYPE_ADJUST);

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_REMARK_LENGTH = 255;

    private final InventoryItemMapper itemMapper;
    private final InventoryFlowMapper flowMapper;
    private final UserMapper userMapper;

    public PageResult<InventoryFlowResponse> search(Long itemId, String flowType, LocalDate dateStart,
                                                    LocalDate dateEnd, long page, long size) {
        long p = page < 1 ? 1 : page;
        long s = Math.min(Math.max(size < 1 ? 20 : size, 1), MAX_PAGE_SIZE);
        if (dateStart != null && dateEnd != null && dateStart.isAfter(dateEnd)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
        LambdaQueryWrapper<InventoryFlow> wrapper = new LambdaQueryWrapper<>();
        if (itemId != null) {
            wrapper.eq(InventoryFlow::getItemId, itemId);
        }
        if (flowType != null && !flowType.isBlank()) {
            wrapper.eq(InventoryFlow::getFlowType, normalizeFlowType(flowType));
        }
        if (dateStart != null) {
            wrapper.ge(InventoryFlow::getCreateTime, dateStart.atStartOfDay());
        }
        if (dateEnd != null) {
            wrapper.lt(InventoryFlow::getCreateTime, dateEnd.plusDays(1).atStartOfDay());
        }
        wrapper.orderByDesc(InventoryFlow::getCreateTime).orderByDesc(InventoryFlow::getId);
        IPage<InventoryFlow> result = flowMapper.selectPage(new Page<>(p, s), wrapper);
        List<InventoryFlowResponse> list = result.getRecords().stream()
                .map(InventoryFlowResponse::from)
                .toList();
        return PageResult.of(list, result.getTotal(), p, s);
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "INVENTORY", action = "FLOW")
    public InventoryFlowResponse createFlow(InventoryFlowRequest request, Long operatorId) {
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        if (request.itemId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "库存条目不能为空");
        }
        String type = normalizeFlowType(request.flowType());
        BigDecimal quantity = normalizeQuantity(type, request.quantity());
        BigDecimal delta = deltaFor(type, quantity);
        String remark = normalizeRemark(request.remark());

        InventoryItem item = itemMapper.lockById(request.itemId());
        if (item == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "库存条目不存在");
        }
        if (item.getStatus() == null || item.getStatus() != 1) {
            throw new BizException(ErrorCode.STATE_ERROR, "库存条目已停用，不能新增流水");
        }
        BigDecimal before = QuantityUtil.normalizeNullableNonNegative(item.getQuantity(), "当前库存");
        BigDecimal after = before.add(delta);
        if (after.signum() < 0) {
            throw new BizException(ErrorCode.STATE_ERROR,
                    TYPE_OUT.equals(type) ? "出库数量不能大于当前库存" : "调整后库存不能小于 0");
        }
        if (after.compareTo(QuantityUtil.MAX) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "入库后库存超出可记录范围");
        }

        LocalDateTime now = LocalDateTime.now();
        InventoryItem update = new InventoryItem();
        update.setId(item.getId());
        update.setQuantity(after);
        update.setUpdateTime(now);
        itemMapper.updateById(update);

        InventoryFlow flow = new InventoryFlow();
        flow.setItemId(item.getId());
        flow.setItemName(item.getName());
        flow.setFlowType(type);
        flow.setChangeQty(delta);
        flow.setBeforeQty(before);
        flow.setAfterQty(after);
        flow.setRemark(remark);
        flow.setOperatorId(operatorId);
        flow.setOperatorName(resolveOperatorName(operatorId));
        flow.setCreateTime(now);
        flowMapper.insert(flow);
        return InventoryFlowResponse.from(flow);
    }

    public static String normalizeFlowType(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "流水类型不能为空");
        }
        String type = raw.trim().toUpperCase();
        if (!TYPES.contains(type)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "非法流水类型: " + raw);
        }
        return type;
    }

    public static BigDecimal normalizeQuantity(String flowType, BigDecimal raw) {
        BigDecimal value = QuantityUtil.normalize(raw, "数量");
        if (TYPE_ADJUST.equals(flowType)) {
            if (value.signum() == 0) {
                throw new BizException(ErrorCode.BAD_REQUEST, "盘点调整数量不能为 0");
            }
            return value;
        }
        if (value.signum() <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    TYPE_IN.equals(flowType) ? "入库数量必须大于 0" : "出库数量必须大于 0");
        }
        return value;
    }

    public static BigDecimal deltaFor(String flowType, BigDecimal quantity) {
        BigDecimal value = normalizeQuantity(flowType, quantity);
        return TYPE_OUT.equals(flowType) ? value.negate() : value;
    }

    private String normalizeRemark(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.trim();
        if (text.length() > MAX_REMARK_LENGTH) {
            throw new BizException(ErrorCode.BAD_REQUEST, "备注不能超过 255 字");
        }
        return text;
    }

    private String resolveOperatorName(Long operatorId) {
        if (operatorId == null) {
            return "系统";
        }
        UserEntity user = userMapper.selectById(operatorId);
        if (user == null) {
            return "用户" + operatorId;
        }
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname().trim();
        }
        return user.getUsername() == null ? "用户" + operatorId : user.getUsername();
    }
}
