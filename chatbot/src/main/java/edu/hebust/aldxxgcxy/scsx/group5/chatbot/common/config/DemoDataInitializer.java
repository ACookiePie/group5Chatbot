package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.config;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.dto.CreateMemberRequest;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.ConstitutionType;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.Gender;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.enums.MemberStatus;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.service.MemberService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.enums.UserRole;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.enums.UserStatus;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
@Profile("demo")
public class DemoDataInitializer implements CommandLineRunner {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final MemberService memberService;

    public DemoDataInitializer(UserMapper userMapper, PasswordEncoder passwordEncoder, MemberService memberService) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.memberService = memberService;
    }

    @Override
    public void run(String... args) {
        if (userMapper.selectCount(Wrappers.emptyWrapper()) > 0) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        UserEntity admin = createUser("admin", "Admin@12345", "系统管理员", UserRole.ADMIN, now);
        UserEntity member = createUser("member", "Member@12345", "青禾", UserRole.USER, now);

        memberService.create(new CreateMemberRequest(
                member.getId(),
                "青禾",
                Gender.FEMALE,
                "13800000001",
                LocalDate.of(1996, 4, 12),
                ConstitutionType.QI_DEFICIENCY,
                List.of("四季调养", "睡眠调养"),
                "偏好温和、易消化的日常饮食内容。",
                MemberStatus.ACTIVE
        ), admin.getId());
        memberService.create(new CreateMemberRequest(
                null,
                "陈知行",
                Gender.MALE,
                "13800000002",
                LocalDate.of(1988, 9, 3),
                ConstitutionType.BALANCED,
                List.of("中药常识", "经络穴位"),
                "关注传统养生知识。",
                MemberStatus.ACTIVE
        ), admin.getId());
        memberService.create(new CreateMemberRequest(
                null,
                "林晚晴",
                Gender.FEMALE,
                "13800000003",
                LocalDate.of(1979, 1, 20),
                ConstitutionType.PHLEGM_DAMPNESS,
                List.of("食疗养生", "情志调养"),
                null,
                MemberStatus.ACTIVE
        ), admin.getId());
    }

    private UserEntity createUser(
            String username,
            String rawPassword,
            String nickname,
            UserRole role,
            LocalDateTime now
    ) {
        UserEntity user = new UserEntity();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setNickname(nickname);
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setTokenVersion(0);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setDeleted(0);
        userMapper.insert(user);
        return user;
    }
}
