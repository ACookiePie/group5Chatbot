package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.LikeEscape;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.CreateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberBrief;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberOptionResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.UpdateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.mapper.MemberMapper;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberService {

    private static final int MAX_PAGE_SIZE = 100;

    private final MemberMapper memberMapper;

    public PageResult<MemberResponse> search(
            String keyword,
            String gender,
            String level,
            long page,
            long size
    ) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        LambdaQueryWrapper<MemberEntity> query = Wrappers.lambdaQuery();
        applyKeyword(query, keyword);
        if (gender != null && !gender.isBlank()) {
            query.eq(MemberEntity::getGender, gender.trim());
        }
        if (level != null && !level.isBlank()) {
            query.eq(MemberEntity::getLevel, level.trim());
        }
        query.orderByDesc(MemberEntity::getUpdateTime).orderByDesc(MemberEntity::getId);
        Page<MemberEntity> result = memberMapper.selectPage(new Page<>(safePage, safeSize), query);
        List<MemberResponse> list = result.getRecords().stream()
                .map(MemberResponse::masked)
                .toList();
        return PageResult.of(list, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public MemberResponse getById(Long id) {
        return MemberResponse.from(requireMember(id));
    }

    public MemberBrief requireBrief(Long id) {
        return MemberBrief.from(requireMember(id));
    }

    public List<MemberBrief> findBriefsByExactName(String name) {
        if (name == null || name.isBlank()) {
            return List.of();
        }
        LambdaQueryWrapper<MemberEntity> query = Wrappers.<MemberEntity>lambdaQuery()
                .eq(MemberEntity::getName, name.trim())
                .orderByAsc(MemberEntity::getId)
                .last("LIMIT 2");
        return memberMapper.selectList(query).stream().map(MemberBrief::from).toList();
    }

    public List<Long> findIdsByNameLike(String name) {
        if (name == null || name.isBlank()) {
            return List.of();
        }
        String value = name.trim();
        if (value.length() > 50) {
            throw new BizException(ErrorCode.BAD_REQUEST, "会员姓名关键字最多 50 个字符");
        }
        return memberMapper.selectIdsByNameLikeIncludingDeleted(LikeEscape.escape(value));
    }

    public Map<Long, String> namesByIds(Collection<Long> ids) {
        Map<Long, String> result = new HashMap<>();
        if (ids == null || ids.isEmpty()) {
            return result;
        }
        List<Long> distinct = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return result;
        }
        for (MemberEntity member : memberMapper.selectByIds(distinct)) {
            result.put(member.getId(), member.getName());
        }
        return result;
    }

    public Map<Long, String> namesByIdsIncludingDeleted(Collection<Long> ids) {
        Map<Long, String> result = new HashMap<>();
        if (ids == null || ids.isEmpty()) {
            return result;
        }
        List<Long> distinct = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return result;
        }
        for (MemberEntity member : memberMapper.selectNamesByIdsIncludingDeleted(distinct)) {
            result.put(member.getId(), member.getName());
        }
        return result;
    }

    public List<MemberOptionResponse> searchOptions(String keyword, long limit) {
        long safeLimit = Math.min(Math.max(limit, 1), 50);
        LambdaQueryWrapper<MemberEntity> query = Wrappers.lambdaQuery();
        applyKeyword(query, keyword);
        query.orderByDesc(MemberEntity::getUpdateTime).orderByDesc(MemberEntity::getId);
        Page<MemberEntity> result = memberMapper.selectPage(new Page<>(1, safeLimit, false), query);
        return result.getRecords().stream().map(MemberOptionResponse::from).toList();
    }

    @Transactional
    public MemberResponse create(CreateMemberRequest request, Long operatorId) {
        String name = requireValidName(request.name());
        String phone = requireValidPhone(request.phone());
        ensurePhoneAvailable(phone, null);
        LocalDateTime now = LocalDateTime.now();
        MemberEntity entity = new MemberEntity();
        entity.setName(name);
        entity.setPhone(phone);
        entity.setGender(trimToEmpty(request.gender()));
        entity.setAge(request.age());
        entity.setLevel(hasText(request.level()) ? request.level().trim() : "普通");
        entity.setTags(encodeTags(request.tags()));
        entity.setRemark(trimToEmpty(request.remark()));
        entity.setCreateBy(operatorId);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        entity.setDeleted(0);
        memberMapper.insert(entity);
        return MemberResponse.from(entity);
    }

    @Transactional
    public MemberResponse update(Long id, UpdateMemberRequest request) {
        requireMember(id);
        String name = requireValidName(request.name());
        String phone = requireValidPhone(request.phone());
        ensurePhoneAvailable(phone, id);
        // 可空字段（尤其是 age、remark）必须显式 set，MyBatis-Plus 默认 NOT_NULL 策略会忽略 null。
        memberMapper.update(null, Wrappers.<MemberEntity>lambdaUpdate()
                .eq(MemberEntity::getId, id)
                .set(MemberEntity::getName, name)
                .set(MemberEntity::getPhone, phone)
                .set(MemberEntity::getGender, trimToEmpty(request.gender()))
                .set(MemberEntity::getAge, request.age())
                .set(MemberEntity::getLevel, hasText(request.level()) ? request.level().trim() : "普通")
                .set(MemberEntity::getTags, encodeTags(request.tags()))
                .set(MemberEntity::getRemark, trimToEmpty(request.remark()))
                .set(MemberEntity::getUpdateTime, LocalDateTime.now()));
        return MemberResponse.from(requireMember(id));
    }

    @Transactional
    public MemberResponse updateRemark(Long id, String remark) {
        MemberEntity entity = requireMember(id);
        String normalized = trimToEmpty(remark);
        if (normalized.length() > 500) {
            throw new BizException(ErrorCode.BAD_REQUEST, "备注最多 500 个字符");
        }
        entity.setRemark(normalized);
        entity.setUpdateTime(LocalDateTime.now());
        memberMapper.updateById(entity);
        return MemberResponse.from(entity);
    }

    @Transactional
    public void delete(Long id) {
        if (memberMapper.softDeleteAndReleasePhone(id, LocalDateTime.now()) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "会员不存在");
        }
    }

    public List<MemberEntity> searchForTool(String keyword, int limit) {
        return searchForTool(keyword, null, limit);
    }

    public List<MemberEntity> searchForTool(String keyword, String level, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 10);
        LambdaQueryWrapper<MemberEntity> query = Wrappers.lambdaQuery();
        applyKeyword(query, keyword);
        if (level != null && !level.isBlank()) {
            query.eq(MemberEntity::getLevel, level.trim());
        }
        query.orderByDesc(MemberEntity::getUpdateTime).orderByDesc(MemberEntity::getId);
        Page<MemberEntity> result = memberMapper.selectPage(new Page<>(1, safeLimit, false), query);
        return result.getRecords();
    }

    private MemberEntity requireMember(Long id) {
        MemberEntity entity = memberMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "会员不存在");
        }
        return entity;
    }

    private void ensurePhoneAvailable(String phone, Long excludeId) {
        LambdaQueryWrapper<MemberEntity> query = Wrappers.<MemberEntity>lambdaQuery()
                .eq(MemberEntity::getPhone, phone);
        if (excludeId != null) {
            query.ne(MemberEntity::getId, excludeId);
        }
        if (memberMapper.selectCount(query) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "手机号已存在");
        }
    }

    private static void applyKeyword(LambdaQueryWrapper<MemberEntity> query, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return;
        }
        String value = keyword.trim();
        if (value.length() > 50) {
            throw new BizException(ErrorCode.BAD_REQUEST, "搜索关键字最多 50 个字符");
        }
        String escaped = LikeEscape.escape(value);
        String pattern = LikeEscape.ESCAPE_SQL;
        query.and(wrapper -> wrapper
                .apply("name LIKE CONCAT('%', {0}, '%') " + pattern, escaped)
                .or()
                .apply("phone LIKE CONCAT('%', {0}, '%') " + pattern, escaped)
                .or()
                .apply("tags LIKE CONCAT('%', {0}, '%') " + pattern, escaped)
                .or()
                .apply("remark LIKE CONCAT('%', {0}, '%') " + pattern, escaped));
    }

    private static String encodeTags(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String value : values) {
            String trimmed = value.trim();
            if (trimmed.contains(",")) {
                throw new BizException(ErrorCode.BAD_REQUEST, "单个标签不能包含英文逗号");
            }
            normalized.add(trimmed);
        }
        return String.join(",", normalized);
    }

    private static String requireValidName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请输入会员姓名");
        }
        String value = raw.trim();
        if (value.length() < 2 || value.length() > 50) {
            throw new BizException(ErrorCode.BAD_REQUEST, "会员姓名长度需为 2-50 个字符");
        }
        return value;
    }

    private static String requireValidPhone(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请输入手机号");
        }
        String value = raw.trim();
        if (!value.matches("^1[3-9]\\d{9}$")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请输入正确的 11 位手机号");
        }
        return value;
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
