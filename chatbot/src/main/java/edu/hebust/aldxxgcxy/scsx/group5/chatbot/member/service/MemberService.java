package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.CreateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.UpdateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;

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
                .map(MemberResponse::from)
                .toList();
        return PageResult.of(list, result.getTotal(), result.getCurrent(), result.getSize());
    }

    public MemberResponse getById(Long id) {
        return MemberResponse.from(requireMember(id));
    }

    @Transactional
    public MemberResponse create(CreateMemberRequest request, Long operatorId) {
        String phone = request.phone().trim();
        ensurePhoneAvailable(phone, null);
        LocalDateTime now = LocalDateTime.now();
        MemberEntity entity = new MemberEntity();
        entity.setName(request.name().trim());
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
        MemberEntity entity = requireMember(id);
        String phone = request.phone().trim();
        ensurePhoneAvailable(phone, id);
        entity.setName(request.name().trim());
        entity.setPhone(phone);
        entity.setGender(trimToEmpty(request.gender()));
        entity.setAge(request.age());
        entity.setLevel(hasText(request.level()) ? request.level().trim() : "普通");
        entity.setTags(encodeTags(request.tags()));
        entity.setRemark(trimToEmpty(request.remark()));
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
        int safeLimit = Math.min(Math.max(limit, 1), 20);
        LambdaQueryWrapper<MemberEntity> query = Wrappers.lambdaQuery();
        applyKeyword(query, keyword);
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
        String escaped = escapeLike(value);
        query.and(wrapper -> wrapper
                .apply("name LIKE CONCAT('%', {0}, '%') ESCAPE '!'", escaped)
                .or()
                .apply("phone LIKE CONCAT('%', {0}, '%') ESCAPE '!'", escaped)
                .or()
                .apply("tags LIKE CONCAT('%', {0}, '%') ESCAPE '!'", escaped)
                .or()
                .apply("remark LIKE CONCAT('%', {0}, '%') ESCAPE '!'", escaped));
    }

    private static String escapeLike(String value) {
        return value
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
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

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
