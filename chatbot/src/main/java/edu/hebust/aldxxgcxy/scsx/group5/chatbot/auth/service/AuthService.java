package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.AuthResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.LoginRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.RegisterRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.platform.PlatformConfigService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.ChangePasswordRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.UpdateProfileRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.UserResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final LoginLogService loginLogService;
    private final LoginAttemptService loginAttemptService;
    private final PlatformConfigService platformConfigService;

    private String dummyPasswordHash;

    @jakarta.annotation.PostConstruct
    void initDummyPassword() {
        dummyPasswordHash = passwordEncoder.encode("not-a-real-user-password");
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String registerEnabled = platformConfigService.getOrDefault("register_enabled", "true").trim();
        if ("false".equalsIgnoreCase(registerEnabled)) {
            throw new BizException(ErrorCode.FORBIDDEN, "注册功能已关闭");
        }
        ensureBcryptCompatible(request.password());
        String username = normalizeUsername(request.username());
        if (userMapper.countByUsernameIncludingDeleted(username) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "用户名已被使用");
        }
        LocalDateTime now = LocalDateTime.now();
        UserEntity user = new UserEntity();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setNickname(hasText(request.nickname()) ? request.nickname().trim() : username);
        user.setAvatar("");
        user.setPhone(request.phone() == null ? "" : request.phone().trim());
        user.setRole("user");
        user.setStatus(1);
        user.setPwdVersion(0);
        user.setLastLoginTime(now);
        user.setCreateTime(now);
        user.setUpdateTime(now);
        user.setDeleted(0);
        userMapper.insert(user);
        return issueAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request, String ip) {
        String username = normalizeUsername(request.username());
        loginAttemptService.checkAllowed(username, ip);
        if (!isBcryptCompatible(request.password())) {
            loginLogService.record(null, username, ip, false, "用户名或密码错误");
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        UserEntity user = findByUsername(username);
        if (user == null) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            loginLogService.record(null, username, ip, false, "用户名或密码错误");
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            loginLogService.record(user.getId(), username, ip, false, "用户名或密码错误");
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            loginLogService.record(user.getId(), username, ip, false, "账户已停用");
            throw new BizException(ErrorCode.TOKEN_INVALID, "账户已停用");
        }
        LocalDateTime now = LocalDateTime.now();
        user.setLastLoginTime(now);
        user.setUpdateTime(now);
        userMapper.updateLoginTime(user.getId(), now);
        loginLogService.record(user.getId(), username, ip, true, "登录成功");
        return issueAuthResponse(user);
    }

    @Transactional
    public void logout(Long userId) {
        if (userMapper.incrementPwdVersion(userId, LocalDateTime.now()) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
    }

    public UserResponse me(Long userId) {
        return UserResponse.from(requireActiveUser(userId));
    }

    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
        UserEntity user = requireActiveUser(userId);
        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<UserEntity> update = Wrappers.<UserEntity>lambdaUpdate()
                .eq(UserEntity::getId, userId)
                .eq(UserEntity::getStatus, 1)
                .set(UserEntity::getUpdateTime, now);
        if (request.nickname() != null) {
            String nickname = request.nickname().trim();
            if (nickname.length() < 2 || nickname.length() > 30) {
                throw new BizException(ErrorCode.BAD_REQUEST, "昵称长度需为 2-30 个字符");
            }
            update.set(UserEntity::getNickname, nickname);
        }
        if (request.avatar() != null) {
            update.set(UserEntity::getAvatar, request.avatar().trim());
        }
        if (request.phone() != null) {
            update.set(UserEntity::getPhone, request.phone().trim());
        }
        if (userMapper.update(null, update) == 0) {
            throw new BizException(ErrorCode.TOKEN_INVALID, "账户状态已变更，请重新登录");
        }
        return UserResponse.from(requireActiveUser(userId));
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        UserEntity user = requireActiveUser(userId);
        if (!passwordEncoder.matches(request.oldPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "原密码不正确");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "新密码不能与原密码相同");
        }
        ensureBcryptCompatible(request.newPassword());
        String newHash = passwordEncoder.encode(request.newPassword());
        if (userMapper.updatePassword(userId, newHash, user.getPassword(), LocalDateTime.now()) == 0) {
            throw new BizException(ErrorCode.CONFLICT, "密码已变更，请重试");
        }
    }

    private UserEntity requireActiveUser(Long userId) {
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(ErrorCode.TOKEN_INVALID, "账户已停用");
        }
        return user;
    }

    private UserEntity findByUsername(String username) {
        return userMapper.selectOne(Wrappers.<UserEntity>lambdaQuery()
                .eq(UserEntity::getUsername, username)
                .last("LIMIT 1"));
    }

    private AuthResponse issueAuthResponse(UserEntity user) {
        JwtTokenService.IssuedToken issued = jwtTokenService.issue(user);
        LocalDateTime expiresAt = LocalDateTime.ofInstant(issued.expiresAt(), ZoneId.systemDefault());
        return new AuthResponse(issued.token(), expiresAt, UserResponse.from(user));
    }

    private static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean isBcryptCompatible(String password) {
        return password != null
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BCRYPT_PASSWORD_BYTES;
    }

    private static void ensureBcryptCompatible(String password) {
        if (!isBcryptCompatible(password)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码 UTF-8 编码后不能超过 72 字节");
        }
    }
}
