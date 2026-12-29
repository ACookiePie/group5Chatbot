package edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.AdminUserResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.admin.dto.ResetPasswordResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.PageResult;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;
    private static final Set<String> ROLES = Set.of("user", "admin");
    private static final char[] TEMP_PASSWORD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public PageResult<AdminUserResponse> search(String keyword, Integer status, String role,
                                                long page, long size) {
        long p = page < 1 ? 1 : page;
        long s = Math.min(Math.max(size < 1 ? 20 : size, 1), MAX_PAGE_SIZE);
        if (status != null && status != 0 && status != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "状态只能为 0 或 1");
        }
        String normalizedRole = null;
        if (role != null && !role.isBlank()) {
            normalizedRole = role.trim().toLowerCase(Locale.ROOT);
            if (!ROLES.contains(normalizedRole)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "角色只能为 user 或 admin");
            }
        }
        LambdaQueryWrapper<UserEntity> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String pattern = escapeLike(keyword.trim());
            wrapper.and(w -> w.like(UserEntity::getUsername, pattern)
                    .or()
                    .like(UserEntity::getNickname, pattern));
        }
        if (status != null) {
            wrapper.eq(UserEntity::getStatus, status);
        }
        if (normalizedRole != null) {
            wrapper.eq(UserEntity::getRole, normalizedRole);
        }
        wrapper.orderByDesc(UserEntity::getCreateTime).orderByDesc(UserEntity::getId);
        IPage<UserEntity> result = userMapper.selectPage(new Page<>(p, s), wrapper);
        List<AdminUserResponse> list = result.getRecords().stream()
                .map(AdminUserResponse::from)
                .toList();
        return PageResult.of(list, result.getTotal(), p, s);
    }

    public AdminUserResponse get(Long id) {
        return AdminUserResponse.from(requireUser(id));
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminUserResponse updateStatus(Long id, Integer status, Long operatorId) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "状态只能为 0 或 1");
        }
        LockedUser locked = lockForAdminMutation(id);
        UserEntity target = locked.target();
        if (status == 0) {
            if (id.equals(operatorId)) {
                throw new BizException(ErrorCode.STATE_ERROR, "不能禁用当前登录账号");
            }
            if (isActiveAdmin(target) && locked.activeAdminCount() <= 1) {
                throw new BizException(ErrorCode.STATE_ERROR, "不能禁用最后一个管理员");
            }
        }
        int rows = userMapper.updateStatusAndInvalidate(id, status, LocalDateTime.now());
        if (rows == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return get(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public ResetPasswordResponse resetPassword(Long id, String requestedPassword) {
        UserEntity target = requireUser(id);
        boolean generated = requestedPassword == null || requestedPassword.isBlank();
        String password = generated ? generateTempPassword() : requestedPassword;
        validatePassword(password);
        String encoded = passwordEncoder.encode(password);
        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<UserEntity> update = Wrappers.<UserEntity>lambdaUpdate()
                .eq(UserEntity::getId, id)
                .eq(UserEntity::getDeleted, 0)
                .set(UserEntity::getPassword, encoded)
                .set(UserEntity::getUpdateTime, now)
                .setSql("pwd_version = pwd_version + 1");
        int rows = userMapper.update(null, update);
        if (rows == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return new ResetPasswordResponse(id, target.getUsername(), password, generated);
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminUserResponse updateRole(Long id, String rawRole, Long operatorId) {
        if (rawRole == null || rawRole.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "角色不能为空");
        }
        String role = rawRole.trim().toLowerCase(Locale.ROOT);
        if (!ROLES.contains(role)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "角色只能为 user 或 admin");
        }
        LockedUser locked = lockForAdminMutation(id);
        UserEntity target = locked.target();
        String currentRole = target.getRole() == null ? "user" : target.getRole().toLowerCase(Locale.ROOT);
        if (currentRole.equals(role)) {
            return AdminUserResponse.from(target);
        }
        if ("admin".equals(currentRole) && "user".equals(role)) {
            if (id.equals(operatorId)) {
                throw new BizException(ErrorCode.STATE_ERROR, "不能修改当前登录管理员的角色");
            }
            if (isActiveAdmin(target) && locked.activeAdminCount() <= 1) {
                throw new BizException(ErrorCode.STATE_ERROR, "不能取消最后一个管理员");
            }
        }
        LambdaUpdateWrapper<UserEntity> update = Wrappers.<UserEntity>lambdaUpdate()
                .eq(UserEntity::getId, id)
                .eq(UserEntity::getDeleted, 0)
                .set(UserEntity::getRole, role)
                .set(UserEntity::getUpdateTime, LocalDateTime.now());
        int rows = userMapper.update(null, update);
        if (rows == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return get(id);
    }

    private UserEntity requireUser(Long id) {
        UserEntity user = id == null ? null : userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    /**
     * Serializes admin role/status mutations across instances: lock the current active admin rows in id
     * order first, then lock and re-read the target so the last-admin check is based on current state.
     */
    private LockedUser lockForAdminMutation(Long id) {
        if (id == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        List<Long> activeAdminIds = userMapper.lockActiveAdminIds();
        UserEntity target = userMapper.selectByIdForUpdate(id);
        if (target == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return new LockedUser(target, activeAdminIds.size());
    }

    private static boolean isActiveAdmin(UserEntity user) {
        return "admin".equalsIgnoreCase(user.getRole())
                && user.getStatus() != null && user.getStatus() == 1;
    }

    private record LockedUser(UserEntity target, int activeAdminCount) {
    }

    private static void validatePassword(String password) {
        if (password.length() < 8 || password.length() > 64) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码长度需为 8-64 位");
        }
        boolean hasLetter = password.chars().anyMatch(Character::isLetter);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasLetter || !hasDigit) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码至少包含一个字母和一个数字");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_PASSWORD_BYTES) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码不能超过 72 字节");
        }
    }

    private static String generateTempPassword() {
        StringBuilder builder = new StringBuilder(12);
        builder.append((char) ('A' + RANDOM.nextInt(26)));
        builder.append((char) ('a' + RANDOM.nextInt(26)));
        builder.append((char) ('0' + RANDOM.nextInt(10)));
        for (int i = 0; i < 9; i++) {
            builder.append(TEMP_PASSWORD_CHARS[RANDOM.nextInt(TEMP_PASSWORD_CHARS.length)]);
        }
        char[] chars = builder.toString().toCharArray();
        for (int i = chars.length - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }
        return new String(chars);
    }

    private static String escapeLike(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
