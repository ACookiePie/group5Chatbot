package edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.CreateInventoryItemRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.InventoryFlowRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.InventoryItemResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.dto.UpdateInventoryItemRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.entity.InventoryItem;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.mapper.InventoryItemMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.biz.inventory.support.QuantityUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLog;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_SPEC_LENGTH = 100;
    private static final int MAX_UNIT_LENGTH = 20;
    private static final int MAX_LOCATION_LENGTH = 50;

    private final InventoryItemMapper itemMapper;
    private final InventoryFlowService flowService;

    public PageResult<InventoryItemResponse> search(String keyword, Integer status, Boolean lowStockOnly,
                                                    long page, long size) {
        long p = page < 1 ? 1 : page;
        long s = Math.min(Math.max(size < 1 ? 20 : size, 1), MAX_PAGE_SIZE);
        if (status != null && status != 0 && status != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "状态只能为 0 或 1");
        }
        LambdaQueryWrapper<InventoryItem> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String pattern = escapeLike(keyword.trim());
            wrapper.and(w -> w.like(InventoryItem::getName, pattern)
                    .or()
                    .like(InventoryItem::getSpec, pattern));
        }
        if (status != null) {
            wrapper.eq(InventoryItem::getStatus, status);
        }
        if (Boolean.TRUE.equals(lowStockOnly)) {
            wrapper.apply("quantity <= safe_stock");
        }
        wrapper.orderByDesc(InventoryItem::getUpdateTime).orderByDesc(InventoryItem::getId);
        IPage<InventoryItem> result = itemMapper.selectPage(new Page<>(p, s), wrapper);
        List<InventoryItemResponse> list = result.getRecords().stream()
                .map(InventoryItemResponse::from)
                .toList();
        return PageResult.of(list, result.getTotal(), p, s);
    }

    public InventoryItemResponse get(Long id) {
        return InventoryItemResponse.from(requireItem(id));
    }

    public InventoryItem requireItem(Long id) {
        InventoryItem item = id == null ? null : itemMapper.selectById(id);
        if (item == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "库存条目不存在");
        }
        return item;
    }

    public InventoryItem resolveItem(Long itemId, String itemName, String spec) {
        if (itemId != null) {
            return requireItem(itemId);
        }
        if (itemName == null || itemName.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请提供 itemId 或 itemName");
        }
        String name = itemName.trim();
        String specFilter = spec == null ? "" : spec.trim();
        LambdaQueryWrapper<InventoryItem> wrapper = new LambdaQueryWrapper<InventoryItem>()
                .eq(InventoryItem::getName, name);
        if (!specFilter.isEmpty()) {
            wrapper.eq(InventoryItem::getSpec, specFilter);
        }
        List<InventoryItem> found = itemMapper.selectList(wrapper);
        if (found.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND,
                    "库存条目不存在: " + name + (specFilter.isEmpty() ? "" : " / " + specFilter));
        }
        if (found.size() > 1) {
            throw new BizException(ErrorCode.STATE_ERROR,
                    "存在多个同名药材「" + name + "」，请提供规格 spec 或 itemId");
        }
        return found.get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "INVENTORY", action = "CREATE")
    public InventoryItemResponse create(CreateInventoryItemRequest request, Long operatorId) {
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        String name = requireName(request.name());
        String spec = normalizeSpec(request.spec());
        String unit = normalizeUnit(request.unit());
        BigDecimal safeStock = QuantityUtil.normalizeNonNegative(request.safeStock(), "安全库存");
        BigDecimal quantity = QuantityUtil.normalizeNullableNonNegative(request.quantity(), "初始数量");
        Integer status = normalizeStatus(request.status(), 1);
        String location = normalizeLocation(request.location());
        if (status == 0 && quantity.signum() > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "停用条目不能设置初始数量");
        }

        if (itemMapper.countByNameAndSpec(name, spec) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "同名同规格库存条目已存在");
        }

        LocalDateTime now = LocalDateTime.now();
        InventoryItem item = new InventoryItem();
        item.setName(name);
        item.setSpec(spec);
        item.setUnit(unit);
        item.setQuantity(QuantityUtil.ZERO);
        item.setSafeStock(safeStock);
        item.setLocation(location);
        item.setStatus(status);
        item.setCreateTime(now);
        item.setUpdateTime(now);
        item.setDeleted(0);
        itemMapper.insert(item);

        if (quantity.signum() > 0) {
            flowService.createFlow(new InventoryFlowRequest(
                    item.getId(), InventoryFlowService.TYPE_IN, quantity, "期初入库"), operatorId);
        }
        return InventoryItemResponse.from(requireItem(item.getId()));
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "INVENTORY", action = "UPDATE")
    public InventoryItemResponse update(Long id, UpdateInventoryItemRequest request) {
        InventoryItem existing = requireItem(id);
        if (request == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求体不能为空");
        }
        String name = requireName(request.name());
        String spec = request.spec() == null ? existing.getSpec() : normalizeSpec(request.spec());
        String unit = request.unit() == null ? existing.getUnit() : normalizeUnit(request.unit());
        BigDecimal safeStock = QuantityUtil.normalizeNonNegative(request.safeStock(), "安全库存");
        String location = request.location() == null ? existing.getLocation() : normalizeLocation(request.location());
        Integer status = normalizeStatus(request.status(), existing.getStatus());

        if (itemMapper.countByNameAndSpecExcludingId(name, spec, id) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "同名同规格库存条目已存在");
        }

        InventoryItem update = new InventoryItem();
        update.setId(id);
        update.setName(name);
        update.setSpec(spec);
        update.setUnit(unit);
        update.setSafeStock(safeStock);
        update.setLocation(location);
        update.setStatus(status);
        update.setUpdateTime(LocalDateTime.now());
        itemMapper.updateById(update);
        return InventoryItemResponse.from(requireItem(id));
    }

    @Transactional(rollbackFor = Exception.class)
    @AuditLog(module = "INVENTORY", action = "DELETE")
    public void delete(Long id) {
        requireItem(id);
        itemMapper.deleteById(id);
    }

    public long countLowStock() {
        return itemMapper.countLowStock();
    }

    private static String requireName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "药材名不能为空");
        }
        String value = raw.trim();
        if (value.length() > MAX_NAME_LENGTH) {
            throw new BizException(ErrorCode.BAD_REQUEST, "药材名不能超过 100 字");
        }
        return value;
    }

    private static String normalizeSpec(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.length() > MAX_SPEC_LENGTH) {
            throw new BizException(ErrorCode.BAD_REQUEST, "规格不能超过 100 字");
        }
        return value;
    }

    private static String normalizeUnit(String raw) {
        String value = raw == null || raw.isBlank() ? "g" : raw.trim();
        if (value.length() > MAX_UNIT_LENGTH) {
            throw new BizException(ErrorCode.BAD_REQUEST, "单位不能超过 20 字");
        }
        return value;
    }

    private static String normalizeLocation(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.length() > MAX_LOCATION_LENGTH) {
            throw new BizException(ErrorCode.BAD_REQUEST, "存放位置不能超过 50 字");
        }
        return value;
    }

    private static Integer normalizeStatus(Integer raw, Integer fallback) {
        Integer value = raw == null ? fallback : raw;
        if (value == null || (value != 0 && value != 1)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "状态只能为 0 或 1");
        }
        return value;
    }

    private static String escapeLike(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
