package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.AuthResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.LoginRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.dto.RegisterRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BusinessException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.JwtService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.ChangePasswordRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.UpdateProfileRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.dto.UserResponse;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.enums.UserRole;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.enums.UserStatus;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final MemberService memberService;
    private final String dummyPasswordHash;

    public AuthService(
            UserMapper userMapper,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            MemberService memberService
    ) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.memberService = memberService;
        this.dummyPasswordHash = passwordEncoder.encode("not-a-real-user-password");
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = normalizeUsername(request.username());
        if (userMapper.countByUsernameIncludingDeleted(username) > 0) {
            throw new BusinessException(ErrorCode.USERNAME_EXISTS);
        }
        LocalDateTime now = LocalDateTime.now();
        UserEntity user = new UserEntity();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setNickname(hasText(request.nickname()) ? request.nickname().trim() : username);
        user.setRole(UserRole.USER);
        user.setStatus(UserStatus.ACTIVE);
        user.setTokenVersion(0);
        user.setLastLoginAt(now);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setDeleted(0);
        userMapper.insert(user);
        memberService.createForRegisteredUser(user, now);
        return issueAuthResponse(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        UserEntity user = findByUsername(normalizeUsername(request.username()));
        if (user == null) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }
        LocalDateTime now = LocalDateTime.now();
        user.setLastLoginAt(now);
        user.setUpdatedAt(now);
        userMapper.updateById(user);
        return issueAuthResponse(user);
    }

    @Transactional
    public void logout(Long userId) {
        if (userMapper.incrementTokenVersion(userId, LocalDateTime.now()) == 0) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
    }

    public UserResponse me(Long userId) {
        return UserResponse.from(requireUser(userId));
    }

    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
        UserEntity user = requireActiveUser(userId);
        if (request.nickname() != null) {
            String nickname = request.nickname().trim();
            if (nickname.length() < 2 || nickname.length() > 30) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST);
            }
            user.setNickname(nickname);
        }
        if (request.avatarUrl() != null) {
            String avatarUrl = request.avatarUrl().trim();
            user.setAvatarUrl(avatarUrl.isEmpty() ? null : avatarUrl);
        }
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        return UserResponse.from(user);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        UserEntity user = requireActiveUser(userId);
        if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.OLD_PASSWORD_INCORRECT);
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.PASSWORD_REUSE);
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        userMapper.incrementTokenVersion(userId, LocalDateTime.now());
    }

    public UserEntity requireActiveUser(Long userId) {
        UserEntity user = requireUser(userId);
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }
        return user;
    }

    public UserEntity requireUser(Long userId) {
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return user;
    }

    private UserEntity findByUsername(String username) {
        return userMapper.selectOne(Wrappers.<UserEntity>lambdaQuery()
                .eq(UserEntity::getUsername, username)
                .last("LIMIT 1"));
    }

    private AuthResponse issueAuthResponse(UserEntity user) {
        JwtService.IssuedToken issued = jwtService.issue(user);
        return new AuthResponse(issued.token(), issued.expiresAt(), UserResponse.from(user));
    }

    private static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
