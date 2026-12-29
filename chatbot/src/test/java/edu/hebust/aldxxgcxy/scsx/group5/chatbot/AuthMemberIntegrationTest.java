package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jayway.jsonpath.JsonPath;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.entity.LoginLogEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.mapper.LoginLogMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.init.AppInitializer;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.TokenEpochService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.mapper.MemberMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool.MemberQueryTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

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
    private MemberMapper memberMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MemberQueryTool memberQueryTool;

    @Autowired
    private LoginLogMapper loginLogMapper;

    @Autowired
    private TokenEpochService tokenEpochService;

    @Autowired
    private AppInitializer appInitializer;

    @Test
    void registerLoginAndCurrentUserWorkWithPlatformContract() throws Exception {
        MvcResult register = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "Herbal_01",
                                  "password": "Herbal123",
                                  "nickname": "小艾",
                                  "phone": "13900001111"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.user.username").value("herbal_01"))
                .andExpect(jsonPath("$.data.user.role").value("user"))
                .andExpect(jsonPath("$.data.user.password").doesNotExist())
                .andReturn();
        String token = JsonPath.read(register.getResponse().getContentAsString(), "$.data.token");

        UserEntity saved = findUser("herbal_01");
        assertThat(saved.getPassword()).isNotEqualTo("Herbal123");
        assertThat(passwordEncoder.matches("Herbal123", saved.getPassword())).isTrue();

        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("小艾"))
                .andExpect(jsonPath("$.data.phone").value("13900001111"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"herbal_01","password":"Other1234"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.CONFLICT.getCode()));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"herbal_01","password":"Wrong1234"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.getCode()));
        assertThat(loginLogMapper.selectCount(new QueryWrapper<LoginLogEntity>()
                .eq("username", "herbal_01").eq("result", 0))).isGreaterThanOrEqualTo(1);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"HERBAL_01","password":"Herbal123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty());
        assertThat(loginLogMapper.selectCount(new QueryWrapper<LoginLogEntity>()
                .eq("username", "herbal_01").eq("result", 1))).isGreaterThanOrEqualTo(1);
    }

    @Test
    void profilePasswordLogoutAndTokenInvalidationLifecycle() throws Exception {
        String firstToken = register("lifecycle_1", "Herbal123", "初始昵称");

        mockMvc.perform(get("/api/user/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.getCode()));

        mockMvc.perform(put("/api/user/profile")
                        .header("Authorization", "Bearer " + firstToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nickname":"更新昵称","avatar":"/uploads/avatar.png","phone":"13900002222"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("更新昵称"))
                .andExpect(jsonPath("$.data.avatar").value("/uploads/avatar.png"))
                .andExpect(jsonPath("$.data.phone").value("13900002222"));

        mockMvc.perform(put("/api/user/profile")
                        .header("Authorization", "Bearer " + firstToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"avatar":"//evil.example/avatar.png"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));

        mockMvc.perform(put("/api/user/password")
                        .header("Authorization", "Bearer " + firstToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"Wrong123","newPassword":"Herbal456"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));

        mockMvc.perform(put("/api/user/password")
                        .header("Authorization", "Bearer " + firstToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"Herbal123","newPassword":"Herbal456"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + firstToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_INVALID.getCode()));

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
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_INVALID.getCode()));
    }

    @Test
    void disabledAccountAndChangedRoleTakeEffectImmediately() throws Exception {
        String token = register("status_user", "Herbal123", "状态用户");
        UserEntity user = findUser("status_user");
        user.setStatus(0);
        userMapper.updateById(user);

        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_INVALID.getCode()));
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"status_user","password":"Herbal123"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_INVALID.getCode()));

        user.setStatus(1);
        user.setRole("admin");
        userMapper.updateById(user);
        mockMvc.perform(get("/api/admin/members").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_INVALID.getCode()));

        String adminToken = login("status_user", "Herbal123");
        mockMvc.perform(get("/api/admin/members").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list").isArray());

        String roleToken = register("role_user", "Herbal123", "角色用户");
        UserEntity roleUser = findUser("role_user");
        roleUser.setRole("admin");
        userMapper.updateById(roleUser);
        mockMvc.perform(get("/api/admin/members").header("Authorization", "Bearer " + roleToken))
                .andExpect(status().isOk());
    }

    @Test
    void normalUserCannotUseAdminMemberApisOrGlobalAiMemberQuery() throws Exception {
        String token = register("ordinary_1", "Herbal123", "普通会员");
        mockMvc.perform(get("/api/admin/members").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.FORBIDDEN.getCode()));

        Long userId = findUser("ordinary_1").getId();
        ToolContext context = new ToolContext(Map.of("userId", userId));
        assertThatThrownBy(() -> memberQueryTool.queryMembers("张伟", 10, context))
                .isInstanceOf(BizException.class)
                .satisfies(error -> assertThat(((BizException) error).getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN));
    }

    @Test
    void adminMemberCrudSearchFiltersAndPhoneReuseAfterDelete() throws Exception {
        String adminToken = login("admin", "admin123");

        MvcResult createdResult = mockMvc.perform(post("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name":"陈皮",
                                  "phone":"13900001234",
                                  "gender":"男",
                                  "age":34,
                                  "level":"金卡",
                                  "tags":["食疗养生","四季调养"],
                                  "remark":"偏好传统养生内容"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("陈皮"))
                .andExpect(jsonPath("$.data.phone").value("13900001234"))
                .andExpect(jsonPath("$.data.tags[0]").value("食疗养生"))
                .andReturn();
        Number idNumber = JsonPath.read(createdResult.getResponse().getContentAsString(), "$.data.id");
        long id = idNumber.longValue();

        mockMvc.perform(get("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("keyword", "陈皮")
                        .param("gender", "男")
                        .param("level", "金卡"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.list[0].id").value(id))
                .andExpect(jsonPath("$.data.list[0].phone").value("139****1234"));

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
                                  "name":"陈皮会员",
                                  "phone":"13900001234",
                                  "gender":"男",
                                  "age":35,
                                  "level":"银卡",
                                  "tags":["情志调养"],
                                  "remark":"已更新"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("陈皮会员"))
                .andExpect(jsonPath("$.data.level").value("银卡"));

        mockMvc.perform(get("/api/admin/members/" + id).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.phone").value("13900001234"))
                .andExpect(jsonPath("$.data.tags[0]").value("情志调养"));

        mockMvc.perform(delete("/api/admin/members/" + id).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        assertThat(memberMapper.selectById(id)).isNull();

        mockMvc.perform(post("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name":"陈皮新档",
                                  "phone":"13900001234",
                                  "gender":"男",
                                  "age":35,
                                  "level":"普通",
                                  "tags":[],
                                  "remark":"删除后复用手机号"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.phone").value("13900001234"));
    }

    @Test
    void duplicatePhoneAndValidationAreRejected() throws Exception {
        String adminToken = login("admin", "admin123");

        mockMvc.perform(post("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"重复手机号","phone":"13800000001","gender":"女","age":30,"level":"普通"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.CONFLICT.getCode()));

        mockMvc.perform(post("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"错误手机号","phone":"12345","age":200}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));

        mockMvc.perform(post("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-valid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()))
                .andExpect(jsonPath("$.message").value(ErrorCode.BAD_REQUEST.getMessage()));
    }

    @Test
    void unknownRoutesWrongMethodsAndNonBearerHeadersBehaveCorrectly() throws Exception {
        String adminToken = login("admin", "admin123");

        mockMvc.perform(get("/api/not-exist").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.getCode()));

        mockMvc.perform(get("/api/auth/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value(ErrorCode.METHOD_NOT_ALLOWED.getCode()));

        mockMvc.perform(get("/not-an-api").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.FORBIDDEN.getCode()));

        mockMvc.perform(get("/api/health").header("Authorization", "abc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("up"));

        mockMvc.perform(get("/api/user/me").header("Authorization", "abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED.getCode()));

        mockMvc.perform(get("/api/health").header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("up"));

        mockMvc.perform(post("/api/auth/login")
                        .header("Authorization", "Bearer invalid-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"admin","password":"admin123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty());
    }

    @Test
    void deletedUsernameAndExpiredEpochAreHandled() throws Exception {
        register("deleted_user", "Herbal123", "已删除用户");
        UserEntity user = findUser("deleted_user");
        userMapper.deleteById(user.getId());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"deleted_user","password":"Herbal456","nickname":"试图复用"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.CONFLICT.getCode()));

        String token = login("admin", "admin123");
        tokenEpochService.rotate();
        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_EXPIRED.getCode()));
    }

    @Test
    void adminAiMemberToolReturnsMaskedReadOnlySummary() throws Exception {
        UserEntity admin = findUser("admin");
        ToolContext context = new ToolContext(Map.of("userId", admin.getId()));
        String result = memberQueryTool.queryMembers("张伟", 10, context);
        Number rows = JsonPath.read(result, "$.rows");
        String name = JsonPath.read(result, "$.items[0].name");
        String phone = JsonPath.read(result, "$.items[0].phone");
        assertThat(rows.intValue()).isEqualTo(1);
        assertThat(name).isEqualTo("张伟");
        assertThat(phone).isEqualTo("138****0001");
        assertThat(result).doesNotContain("13800000001");
        assertThat(result).doesNotContain("偏好艾灸调理");
    }

    @Test
    void memberQueryToolFiltersByLevelAndCapsAtTen() {
        UserEntity admin = findUser("admin");
        ToolContext context = new ToolContext(Map.of("userId", admin.getId()));
        for (int i = 0; i < 12; i++) {
            MemberEntity member = new MemberEntity();
            member.setName("限额会员" + i);
            member.setPhone("1370000" + String.format("%04d", 2000 + i));
            member.setGender("男");
            member.setAge(30);
            member.setLevel(i < 2 ? "测试等级" : "普通");
            member.setTags("");
            member.setRemark("");
            member.setCreateBy(1L);
            member.setDeleted(0);
            memberMapper.insert(member);
        }

        String filtered = memberQueryTool.queryMembers("", "测试等级", 10, context);
        assertThat(((Number) JsonPath.read(filtered, "$.rows")).intValue()).isEqualTo(2);
        assertThat(filtered).contains("\"level\":\"测试等级\"").doesNotContain("\"level\":\"普通\"");

        String capped = memberQueryTool.queryMembers("", null, 50, context);
        assertThat(((Number) JsonPath.read(capped, "$.rows")).intValue()).isEqualTo(10);
    }

    @Test
    void bcryptRejectsPasswordsOver72Utf8Bytes() throws Exception {
        String password = "a1" + "汉".repeat(30);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"long_pass","password":"%s","nickname":"长密码"}
                                """.formatted(password)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void loginFailuresAreRateLimitedPerUsernameAndTrustedIp() throws Exception {
        register("rate_limit_user", "Herbal123", "限流用户");
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"username":"rate_limit_user","password":"Wrong1234"}
                                    """))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"rate_limit_user","password":"Herbal123"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(ErrorCode.RATE_LIMITED.getCode()));
    }

    @Test
    void untrustedRemoteAddressCannotSpoofLoginLogIp() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.50");
                            return request;
                        })
                        .header("X-Forwarded-For", "203.0.113.9")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"spoof_user","password":"Wrong1234"}
                                """))
                .andExpect(status().isUnauthorized());

        LoginLogEntity latest = loginLogMapper.selectOne(new QueryWrapper<LoginLogEntity>()
                .eq("username", "spoof_user")
                .eq("result", 0)
                .orderByDesc("id")
                .last("LIMIT 1"));
        assertThat(latest.getIp()).isEqualTo("192.168.1.50");
    }

    @Test
    void initializerRestoresLogicallyDeletedAdminWithoutDuplicateInsert() throws Exception {
        UserEntity original = findUser("admin");
        int previousVersion = original.getPwdVersion();
        userMapper.deleteById(original.getId());
        assertThat(findUser("admin")).isNull();

        appInitializer.run(new DefaultApplicationArguments(new String[0]));

        UserEntity restored = findUser("admin");
        assertThat(restored).isNotNull();
        assertThat(restored.getRole()).isEqualTo("admin");
        assertThat(restored.getStatus()).isEqualTo(1);
        assertThat(restored.getPwdVersion()).isEqualTo(previousVersion + 1);
        assertThat(passwordEncoder.matches("Admin@12345", restored.getPassword())).isTrue();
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
        return userMapper.selectOne(new QueryWrapper<UserEntity>().eq("username", username));
    }

}
