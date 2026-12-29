package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import com.jayway.jsonpath.JsonPath;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BusinessException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.AuthPrincipal;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberProfileEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.mapper.MemberProfileMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool.MemberAiSummary;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool.MemberQueryTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.enums.UserRole;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.enums.UserStatus;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthMemberIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private MemberProfileMapper memberProfileMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MemberQueryTool memberQueryTool;

    private UserEntity admin;

    @BeforeEach
    void setUpAdmin() {
        LocalDateTime now = LocalDateTime.now();
        admin = new UserEntity();
        admin.setUsername("admin");
        admin.setPasswordHash(passwordEncoder.encode("Admin@12345"));
        admin.setNickname("系统管理员");
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin.setTokenVersion(0);
        admin.setCreatedAt(now);
        admin.setUpdatedAt(now);
        admin.setDeleted(0);
        userMapper.insert(admin);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registerLoginAndAutoCreateMemberProfile() throws Exception {
        MvcResult register = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "Herbal_01",
                                  "password": "Herbal123",
                                  "nickname": "小艾"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.user.username").value("herbal_01"))
                .andExpect(jsonPath("$.data.user.role").value("USER"))
                .andExpect(jsonPath("$.data.user.password").doesNotExist())
                .andReturn();
        String token = JsonPath.read(register.getResponse().getContentAsString(), "$.data.token");

        UserEntity saved = userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<UserEntity>()
                        .eq("username", "herbal_01")
        );
        assertThat(saved.getPasswordHash()).isNotEqualTo("Herbal123");
        assertThat(passwordEncoder.matches("Herbal123", saved.getPasswordHash())).isTrue();

        mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberNo").value(org.hamcrest.Matchers.startsWith("M")))
                .andExpect(jsonPath("$.data.displayName").value("小艾"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"HERBAL_01","password":"Herbal123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"herbal_01","password":"Other1234"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.USERNAME_EXISTS.code()));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"herbal_01","password":"Wrong1234"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_CREDENTIALS.code()));
    }

    @Test
    void profilePasswordLogoutAndTokenInvalidationLifecycle() throws Exception {
        String firstToken = register("lifecycle_1", "Herbal123", "初始昵称");

        mockMvc.perform(get("/api/user/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.code()));

        mockMvc.perform(put("/api/user/profile")
                        .header("Authorization", "Bearer " + firstToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nickname":"更新昵称","avatarUrl":"/uploads/avatar.png"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("更新昵称"))
                .andExpect(jsonPath("$.data.avatarUrl").value("/uploads/avatar.png"));

        mockMvc.perform(put("/api/user/password")
                        .header("Authorization", "Bearer " + firstToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"Wrong123","newPassword":"Herbal456"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.OLD_PASSWORD_INCORRECT.code()));

        mockMvc.perform(put("/api/user/password")
                        .header("Authorization", "Bearer " + firstToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"Herbal123","newPassword":"Herbal456"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + firstToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"lifecycle_1","password":"Herbal123"}
                                """))
                .andExpect(status().isUnauthorized());

        String secondToken = login("lifecycle_1", "Herbal456");
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disabledAccountAndChangedRoleTakeEffectImmediately() throws Exception {
        String token = register("status_user", "Herbal123", "状态用户");
        UserEntity user = findUser("status_user");
        user.setStatus(UserStatus.DISABLED);
        userMapper.updateById(user);

        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"status_user","password":"Herbal123"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.ACCOUNT_DISABLED.code()));

        user.setStatus(UserStatus.ACTIVE);
        user.setRole(UserRole.ADMIN);
        userMapper.updateById(user);
        String activeToken = login("status_user", "Herbal123");

        mockMvc.perform(get("/api/admin/members").header("Authorization", "Bearer " + activeToken))
                .andExpect(status().isOk());
    }

    @Test
    void normalUserCannotUseAdminMemberApisOrAiGlobalSearch() throws Exception {
        String token = register("ordinary_1", "Herbal123", "普通会员");
        mockMvc.perform(get("/api/admin/members").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.FORBIDDEN.code()));

        AuthPrincipal principal = new AuthPrincipal(findUser("ordinary_1").getId(), "ordinary_1", "USER");
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_USER"))
                )
        );
        assertThat(memberQueryTool.getCurrentMember().displayName()).isEqualTo("普通会员");
        assertThatThrownBy(() -> memberQueryTool.searchMembers("普通", 10))
                .isInstanceOf(BusinessException.class)
                .satisfies(error -> assertThat(((BusinessException) error).errorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    @Test
    void adminMemberCrudSearchAndSoftDelete() throws Exception {
        String adminToken = login("admin", "Admin@12345");

        MvcResult createdResult = mockMvc.perform(post("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName":"陈皮",
                                  "gender":"MALE",
                                  "phone":"13800001234",
                                  "birthDate":"1992-06-18",
                                  "constitutionType":"BALANCED",
                                  "focusAreas":["食疗养生","四季调养"],
                                  "remark":"偏好传统养生内容",
                                  "status":"ACTIVE"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.memberNo").value(org.hamcrest.Matchers.startsWith("M")))
                .andExpect(jsonPath("$.data.displayName").value("陈皮"))
                .andExpect(jsonPath("$.data.focusAreas[0]").value("食疗养生"))
                .andReturn();
        Number idNumber = JsonPath.read(createdResult.getResponse().getContentAsString(), "$.data.id");
        long id = idNumber.longValue();

        mockMvc.perform(get("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("keyword", "陈皮")
                        .param("status", "ACTIVE")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(id));

        mockMvc.perform(get("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("keyword", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));

        mockMvc.perform(get("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("keyword", "_"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));

        mockMvc.perform(put("/api/admin/members/" + id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName":"陈皮会员",
                                  "gender":"MALE",
                                  "phone":"13800001234",
                                  "birthDate":"1992-06-18",
                                  "constitutionType":"QI_STAGNATION",
                                  "focusAreas":["情志调养"],
                                  "remark":"已更新",
                                  "status":"DISABLED"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayName").value("陈皮会员"))
                .andExpect(jsonPath("$.data.constitutionType").value("QI_STAGNATION"))
                .andExpect(jsonPath("$.data.status").value("DISABLED"));

        mockMvc.perform(get("/api/admin/members/" + id).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.focusAreas[0]").value("情志调养"));

        mockMvc.perform(delete("/api/admin/members/" + id).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        MemberProfileEntity deleted = memberProfileMapper.selectById(id);
        assertThat(deleted).isNull();
        mockMvc.perform(get("/api/admin/members/" + id).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.MEMBER_NOT_FOUND.code()));

        mockMvc.perform(get("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("keyword", "陈皮会员"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void selfProfileUpdateValidationAndAiSummaryScope() throws Exception {
        String token = register("self_member", "Herbal123", "自管会员");

        mockMvc.perform(put("/api/members/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName":"自管会员",
                                  "gender":"FEMALE",
                                  "phone":"13900001111",
                                  "birthDate":"1995-03-08",
                                  "constitutionType":"YIN_DEFICIENCY",
                                  "focusAreas":["睡眠调养","中药常识"],
                                  "remark":"仅自己和管理员可见"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.phone").value("13900001111"))
                .andExpect(jsonPath("$.data.focusAreas.length()").value(2));

        mockMvc.perform(put("/api/members/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName":"自管会员","phone":"not-a-phone","focusAreas":["测试"]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_REQUEST.code()));

        AuthPrincipal adminPrincipal = new AuthPrincipal(admin.getId(), admin.getUsername(), "ADMIN");
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        adminPrincipal,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );
        List<MemberAiSummary> summaries = memberQueryTool.searchMembers("自管", 5);
        assertThat(summaries).hasSize(1);
        assertThat(summaries.get(0).displayName()).isEqualTo("自管会员");
        assertThat(summaries.get(0).focusAreas()).containsExactly("睡眠调养", "中药常识");
    }

    @Test
    void adminDeletingLinkedProfileAllowsUserOrAdminToRebuildIt() throws Exception {
        String adminToken = login("admin", "Admin@12345");
        String userToken = register("rebind_user", "Herbal123", "重建会员");
        UserEntity user = findUser("rebind_user");

        MvcResult initialProfile = mockMvc.perform(
                        get("/api/members/me").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andReturn();
        Number initialIdNumber = JsonPath.read(initialProfile.getResponse().getContentAsString(), "$.data.id");
        String initialMemberNo = JsonPath.read(
                initialProfile.getResponse().getContentAsString(), "$.data.memberNo");

        mockMvc.perform(delete("/api/admin/members/" + initialIdNumber.longValue())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        MvcResult recreatedProfile = mockMvc.perform(
                        get("/api/members/me").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayName").value("重建会员"))
                .andReturn();
        Number recreatedIdNumber = JsonPath.read(recreatedProfile.getResponse().getContentAsString(), "$.data.id");
        String recreatedMemberNo = JsonPath.read(
                recreatedProfile.getResponse().getContentAsString(), "$.data.memberNo");
        assertThat(recreatedIdNumber.longValue()).isNotEqualTo(initialIdNumber.longValue());
        assertThat(recreatedMemberNo).isNotEqualTo(initialMemberNo);

        mockMvc.perform(delete("/api/admin/members/" + recreatedIdNumber.longValue())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId":%d,
                                  "displayName":"管理员重建",
                                  "gender":"FEMALE",
                                  "constitutionType":"BALANCED",
                                  "status":"ACTIVE"
                                }
                                """.formatted(user.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.displayName").value("管理员重建"));

        mockMvc.perform(get("/api/members/me").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayName").value("管理员重建"))
                .andExpect(jsonPath("$.data.memberNo").value(org.hamcrest.Matchers.startsWith("M")));
    }

    @Test
    void unknownRoutesAndUnsupportedMethodsReturnExpectedErrors() throws Exception {
        String adminToken = login("admin", "Admin@12345");

        mockMvc.perform(get("/api/not-exist").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.code()));

        mockMvc.perform(get("/api/auth/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value(ErrorCode.METHOD_NOT_ALLOWED.code()));

        mockMvc.perform(get("/not-an-api").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.FORBIDDEN.code()));
    }

    @Test
    void nonBearerAuthorizationHeaderDoesNotBlockPublicEndpoint() throws Exception {
        mockMvc.perform(get("/api/health").header("Authorization", "abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"));

        mockMvc.perform(get("/api/user/me").header("Authorization", "abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.code()));

        mockMvc.perform(get("/api/health").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.code()));
    }

    @Test
    void deletedUsernameStillReportsUsernameConflictOnReRegistration() throws Exception {
        register("deleted_user", "Herbal123", "已删除用户");
        UserEntity user = findUser("deleted_user");
        userMapper.deleteById(user.getId());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"deleted_user","password":"Herbal456","nickname":"试图复用"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.USERNAME_EXISTS.code()));
    }

    private String register(String username, String password, String nickname) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s","nickname":"%s"}
                                """.formatted(username, password, nickname)))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.token");
    }

    private String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.data.token");
    }

    private UserEntity findUser(String username) {
        return userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<UserEntity>()
                        .eq("username", username)
        );
    }
}
