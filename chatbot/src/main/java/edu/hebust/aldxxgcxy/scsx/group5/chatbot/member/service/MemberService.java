package edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.api.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BusinessException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.CreateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.MemberProfileResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.UpdateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.UpdateMyMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberProfileEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.ConstitutionType;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.Gender;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.MemberStatus;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.mapper.MemberProfileMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool.MemberAiSummary;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

@Service
public class MemberService {

    private static final DateTimeFormatter MEMBER_NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final int MAX_PAGE_SIZE = 100;

    private final MemberProfileMapper memberMapper;
    private final UserMapper userMapper;

    public MemberService(MemberProfileMapper memberMapper, UserMapper userMapper) {
        this.memberMapper = memberMapper;
        this.userMapper = userMapper;
    }

    @Transactional
    public MemberProfileResponse createForRegisteredUser(UserEntity user, LocalDateTime now) {
        MemberProfileEntity existing = findByUserId(user.getId());
        if (existing != null) {
            return MemberProfileResponse.from(existing);
        }
        MemberProfileEntity entity = newMemberEntity();
        entity.setUserId(user.getId());
        entity.setDisplayName(user.getNickname());
        entity.setCreatedBy(user.getId());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        insertWithMemberNo(entity);
        return MemberProfileResponse.from(entity);
    }

    public MemberProfileResponse getMyProfile(Long userId) {
        MemberProfileEntity entity = ensureProfile(userId);
        return MemberProfileResponse.from(entity);
    }

    @Transactional
    public MemberProfileResponse updateMyProfile(Long userId, UpdateMyMemberRequest request) {
        MemberProfileEntity entity = ensureProfile(userId);
        entity.setDisplayName(request.displayName().trim());
        entity.setGender(request.gender() == null ? Gender.UNSPECIFIED : request.gender());
        entity.setPhone(trimToNull(request.phone()));
        entity.setBirthDate(request.birthDate());
        entity.setConstitutionType(request.constitutionType() == null
                ? ConstitutionType.UNKNOWN
                : request.constitutionType());
        entity.setFocusAreas(encodeFocusAreas(request.focusAreas()));
        entity.setRemark(trimToNull(request.remark()));
        entity.setUpdatedAt(LocalDateTime.now());
        memberMapper.updateById(entity);
        return MemberProfileResponse.from(entity);
    }

    public PageResult<MemberProfileResponse> search(
            String keyword,
            MemberStatus status,
            ConstitutionType constitutionType,
            long page,
            long size
    ) {
        long safePage = Math.max(page, 1);
        long safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        LambdaQueryWrapper<MemberProfileEntity> query = Wrappers.lambdaQuery();
        applyKeyword(query, keyword);
        if (status != null) {
            query.eq(MemberProfileEntity::getStatus, status);
        }
        if (constitutionType != null) {
            query.eq(MemberProfileEntity::getConstitutionType, constitutionType);
        }
        query.orderByDesc(MemberProfileEntity::getUpdatedAt).orderByDesc(MemberProfileEntity::getId);
        Page<MemberProfileEntity> result = memberMapper.selectPage(new Page<>(safePage, safeSize), query);
        List<MemberProfileResponse> items = result.getRecords().stream()
                .map(MemberProfileResponse::from)
                .toList();
        return PageResult.of(items, result.getTotal(), result.getCurrent(), result.getSize(), result.getPages());
    }

    public MemberProfileResponse getById(Long id) {
        return MemberProfileResponse.from(requireMember(id));
    }

    @Transactional
    public MemberProfileResponse create(CreateMemberRequest request, Long operatorId) {
        if (request.userId() != null) {
            UserEntity user = userMapper.selectById(request.userId());
            if (user == null) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND);
            }
            if (findByUserId(request.userId()) != null) {
                throw new BusinessException(ErrorCode.MEMBER_ALREADY_EXISTS);
            }
        }
        LocalDateTime now = LocalDateTime.now();
        MemberProfileEntity entity = newMemberEntity();
        entity.setUserId(request.userId());
        entity.setDisplayName(request.displayName().trim());
        entity.setGender(request.gender() == null ? Gender.UNSPECIFIED : request.gender());
        entity.setPhone(trimToNull(request.phone()));
        entity.setBirthDate(request.birthDate());
        entity.setConstitutionType(request.constitutionType() == null
                ? ConstitutionType.UNKNOWN
                : request.constitutionType());
        entity.setFocusAreas(encodeFocusAreas(request.focusAreas()));
        entity.setRemark(trimToNull(request.remark()));
        entity.setStatus(request.status() == null ? MemberStatus.ACTIVE : request.status());
        entity.setCreatedBy(operatorId);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        insertWithMemberNo(entity);
        return MemberProfileResponse.from(entity);
    }

    @Transactional
    public MemberProfileResponse update(Long id, UpdateMemberRequest request) {
        MemberProfileEntity entity = requireMember(id);
        entity.setDisplayName(request.displayName().trim());
        entity.setGender(request.gender() == null ? Gender.UNSPECIFIED : request.gender());
        entity.setPhone(trimToNull(request.phone()));
        entity.setBirthDate(request.birthDate());
        entity.setConstitutionType(request.constitutionType() == null
                ? ConstitutionType.UNKNOWN
                : request.constitutionType());
        entity.setFocusAreas(encodeFocusAreas(request.focusAreas()));
        entity.setRemark(trimToNull(request.remark()));
        if (request.status() != null) {
            entity.setStatus(request.status());
        }
        entity.setUpdatedAt(LocalDateTime.now());
        memberMapper.updateById(entity);
        return MemberProfileResponse.from(entity);
    }

    @Transactional
    public void delete(Long id) {
        if (memberMapper.detachAndSoftDelete(id, LocalDateTime.now()) == 0) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
    }

    public List<MemberAiSummary> searchActiveForAi(String keyword, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 20);
        LambdaQueryWrapper<MemberProfileEntity> query = Wrappers.lambdaQuery();
        query.eq(MemberProfileEntity::getStatus, MemberStatus.ACTIVE);
        applyKeyword(query, keyword);
        query.orderByDesc(MemberProfileEntity::getUpdatedAt).orderByDesc(MemberProfileEntity::getId);
        Page<MemberProfileEntity> result = memberMapper.selectPage(new Page<>(1, safeLimit, false), query);
        return result.getRecords().stream().map(MemberAiSummary::from).toList();
    }

    public MemberAiSummary getCurrentSummary(Long userId) {
        return MemberAiSummary.from(ensureProfile(userId));
    }

    private MemberProfileEntity ensureProfile(Long userId) {
        MemberProfileEntity existing = findByUserId(userId);
        if (existing != null) {
            return existing;
        }
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        MemberProfileEntity entity = newMemberEntity();
        entity.setUserId(userId);
        entity.setDisplayName(user.getNickname());
        entity.setCreatedBy(userId);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        insertWithMemberNo(entity);
        return entity;
    }

    private MemberProfileEntity findByUserId(Long userId) {
        return memberMapper.selectOne(Wrappers.<MemberProfileEntity>lambdaQuery()
                .eq(MemberProfileEntity::getUserId, userId)
                .last("LIMIT 1"));
    }

    private MemberProfileEntity requireMember(Long id) {
        MemberProfileEntity entity = memberMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        return entity;
    }

    private MemberProfileEntity newMemberEntity() {
        MemberProfileEntity entity = new MemberProfileEntity();
        entity.setGender(Gender.UNSPECIFIED);
        entity.setConstitutionType(ConstitutionType.UNKNOWN);
        entity.setStatus(MemberStatus.ACTIVE);
        entity.setMemberNo("PENDING-" + UUID.randomUUID());
        entity.setDeleted(0);
        return entity;
    }

    private void insertWithMemberNo(MemberProfileEntity entity) {
        memberMapper.insert(entity);
        entity.setMemberNo("M" + LocalDate.now().format(MEMBER_NO_DATE) + String.format("%06d", entity.getId()));
        memberMapper.updateById(entity);
    }

    private static void applyKeyword(LambdaQueryWrapper<MemberProfileEntity> query, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return;
        }
        String value = keyword.trim();
        if (value.length() > 50) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        String escaped = escapeLike(value);
        query.and(wrapper -> wrapper
                .apply("member_no LIKE CONCAT('%', {0}, '%') ESCAPE '!'", escaped)
                .or()
                .apply("display_name LIKE CONCAT('%', {0}, '%') ESCAPE '!'", escaped)
                .or()
                .apply("phone LIKE CONCAT('%', {0}, '%') ESCAPE '!'", escaped)
                .or()
                .apply("focus_areas LIKE CONCAT('%', {0}, '%') ESCAPE '!'", escaped));
    }

    private static String escapeLike(String value) {
        return value
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }

    private static String encodeFocusAreas(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        for (String value : values) {
            String trimmed = value.trim();
            if (trimmed.contains(",")) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST);
            }
            normalized.add(trimmed);
        }
        return String.join(",", normalized);
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
