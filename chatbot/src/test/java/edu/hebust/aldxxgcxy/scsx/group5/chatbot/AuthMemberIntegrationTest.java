package edu.hebust.aldxxgcxy.scsx.group5.chatbot;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.jayway.jsonpath.JsonPath;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingAction;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.PendingActionService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant.ToolRegistry;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.entity.LoginLogEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.mapper.LoginLogMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLogRecord;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.aspect.AuditLogRecordMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.init.AppInitializer;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.TokenEpochService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.JsonUtil;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.action.MemberActionTypes;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.entity.MemberEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.mapper.MemberMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool.MemberQueryTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.member.tool.MemberProposalTool;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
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
import tools.jackson.core.type.TypeReference;

import java.util.Arrays;
import java.util.List;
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
    private MemberProposalTool memberProposalTool;

    @Autowired
    private LoginLogMapper loginLogMapper;

    @Autowired
    private PendingActionMapper pendingActionMapper;

    @Autowired
    private PendingActionService pendingActionService;

    @Autowired
    private AuditLogRecordMapper auditLogRecordMapper;

    @Autowired
    private ToolRegistry toolRegistry;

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
                .andExpect(jsonPath("$.data.expiresAt").value(org.hamcrest.Matchers.matchesPattern(
                        "\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}")))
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
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.expiresAt").value(org.hamcrest.Matchers.matchesPattern(
                        "\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}")));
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
    void memberUpdateClearsNullableAgeAndValidatesTrimmedFields() throws Exception {
        String adminToken = login("admin", "admin123");
        MvcResult created = mockMvc.perform(post("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"清空测试会员","phone":"13900004444","gender":"男","age":34,"level":"金卡","remark":"初始备注"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long id = ((Number) JsonPath.read(created.getResponse().getContentAsString(), "$.data.id")).longValue();

        MvcResult updated = mockMvc.perform(put("/api/admin/members/" + id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" 清空测试改名 ","phone":" 13900004444 ","gender":"","age":null,"level":"","tags":[],"remark":null}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("清空测试改名"))
                .andExpect(jsonPath("$.data.phone").value("13900004444"))
                .andReturn();
        Object age = JsonPath.read(updated.getResponse().getContentAsString(), "$.data.age");
        assertThat(age).isNull();
        MemberEntity stored = memberMapper.selectById(id);
        assertThat(stored.getAge()).isNull();
        assertThat(stored.getRemark()).isEmpty();
        assertThat(stored.getName()).isEqualTo("清空测试改名");

        MvcResult fetched = mockMvc.perform(get("/api/admin/members/" + id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("清空测试改名"))
                .andExpect(jsonPath("$.data.phone").value("13900004444"))
                .andExpect(jsonPath("$.data.remark").value(""))
                .andReturn();
        assertThat((Object) JsonPath.read(fetched.getResponse().getContentAsString(), "$.data.age")).isNull();

        mockMvc.perform(put("/api/admin/members/" + id)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" 张 ","phone":"13900004444"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));

        mockMvc.perform(post("/api/admin/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" 张 ","phone":"13900005555"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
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
        try {
            tokenEpochService.rotate();
            mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value(ErrorCode.TOKEN_EXPIRED.getCode()));
        } finally {
            tokenEpochService.invalidateCache();
        }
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
    void adminMemberProposalsWaitForConfirmationThenExecuteAndAudit() throws Exception {
        UserEntity admin = findUser("admin");
        ToolContext context = new ToolContext(Map.of(
                "userId", admin.getId(),
                "sessionId", 9L,
                "messageId", 19L
        ));
        String rawPhone = "13900007777";

        assertThat(toolRegistry.hasTool(MemberActionTypes.TOOL_PROPOSE_CREATE_MEMBER)).isTrue();
        assertThat(toolRegistry.hasTool(MemberActionTypes.TOOL_PROPOSE_UPDATE_MEMBER_REMARK)).isTrue();

        String firstProposal = memberProposalTool.proposeCreateMember(
                "新会员",
                rawPhone,
                "女",
                33,
                "银卡",
                List.of("食疗养生", "四季调养"),
                "旧备注",
                context
        );
        long createActionId = ((Number) JsonPath.read(firstProposal, "$.actionId")).longValue();
        assertThat((String) JsonPath.read(firstProposal, "$.status")).isEqualTo("PROPOSED");

        String duplicateProposal = memberProposalTool.proposeCreateMember(
                "新会员",
                rawPhone,
                "女",
                33,
                "银卡",
                List.of("食疗养生", "四季调养"),
                "旧备注",
                context
        );
        assertThat(((Number) JsonPath.read(duplicateProposal, "$.actionId")).longValue())
                .isEqualTo(createActionId);
        assertThat(pendingActionMapper.selectCount(new QueryWrapper<PendingAction>()
                .eq("idempotency_key", pendingActionMapper.selectById(createActionId).getIdempotencyKey())))
                .isEqualTo(1);

        PendingAction proposedCreate = pendingActionMapper.selectById(createActionId);
        assertThat(proposedCreate.getStatus()).isEqualTo("PROPOSED");
        assertThat(proposedCreate.getActionType()).isEqualTo(MemberActionTypes.CREATE_MEMBER);
        assertThat(proposedCreate.getPayloadJson()).contains(rawPhone);
        List<Map<String, Object>> createPreview = parsePreview(proposedCreate.getPreviewJson());
        assertThat(createPreview)
                .extracting(field -> field.get("label"))
                .containsExactly("姓名", "手机号", "性别", "年龄", "等级", "标签", "备注");
        Map<String, Object> phoneField = createPreview.stream()
                .filter(field -> "手机号".equals(field.get("label")))
                .findFirst()
                .orElseThrow();
        assertThat(phoneField.get("value")).isEqualTo("139****7777");
        assertThat(proposedCreate.getPreviewJson()).doesNotContain(rawPhone);
        assertThat(memberMapper.selectCount(new QueryWrapper<MemberEntity>().eq("phone", rawPhone))).isZero();

        PendingAction executedCreate = pendingActionService.confirm(createActionId, admin.getId());
        assertThat(executedCreate.getStatus()).isEqualTo("EXECUTED");
        assertThat(executedCreate.getResultJson()).contains("memberId").doesNotContain(rawPhone);
        MemberEntity created = memberMapper.selectOne(new QueryWrapper<MemberEntity>().eq("phone", rawPhone));
        assertThat(created).isNotNull();
        assertThat(created.getName()).isEqualTo("新会员");
        assertThat(created.getCreateBy()).isEqualTo(admin.getId());

        String completedRetry = memberProposalTool.proposeCreateMember(
                "新会员",
                rawPhone,
                "女",
                33,
                "银卡",
                List.of("食疗养生", "四季调养"),
                "旧备注",
                context
        );
        assertThat(((Number) JsonPath.read(completedRetry, "$.actionId")).longValue()).isEqualTo(createActionId);
        assertThat((String) JsonPath.read(completedRetry, "$.status")).isEqualTo("EXECUTED");

        AuditLogRecord createAudit = auditLogRecordMapper.selectOne(new QueryWrapper<AuditLogRecord>()
                .eq("module", "ASSISTANT")
                .eq("action", "EXECUTE")
                .eq("method", "execute")
                .orderByDesc("id")
                .last("LIMIT 1"));
        assertThat(createAudit).isNotNull();
        assertThat(createAudit.getSuccess()).isEqualTo(1);
        assertThat(createAudit.getParamsMasked()).doesNotContain(rawPhone);

        String updateProposal = memberProposalTool.proposeUpdateMemberRemark(
                created.getId(),
                "偏好艾灸调理",
                context
        );
        long updateActionId = ((Number) JsonPath.read(updateProposal, "$.actionId")).longValue();
        PendingAction proposedUpdate = pendingActionMapper.selectById(updateActionId);
        assertThat(proposedUpdate.getStatus()).isEqualTo("PROPOSED");
        assertThat(proposedUpdate.getActionType()).isEqualTo(MemberActionTypes.UPDATE_MEMBER_REMARK);
        List<Map<String, Object>> updatePreview = parsePreview(proposedUpdate.getPreviewJson());
        assertThat(updatePreview)
                .extracting(field -> field.get("label"))
                .containsExactly("会员", "备注");
        assertThat(updatePreview.get(1).get("before")).isEqualTo("旧备注");
        assertThat(updatePreview.get(1).get("after")).isEqualTo("偏好艾灸调理");
        assertThat(memberMapper.selectById(created.getId()).getRemark()).isEqualTo("旧备注");

        PendingAction executedUpdate = pendingActionService.confirm(updateActionId, admin.getId());
        assertThat(executedUpdate.getStatus()).isEqualTo("EXECUTED");
        MemberEntity updated = memberMapper.selectById(created.getId());
        assertThat(updated.getRemark()).isEqualTo("偏好艾灸调理");
        assertThat(updated.getPhone()).isEqualTo(rawPhone);
        assertThat(updated.getName()).isEqualTo("新会员");
    }

    @Test
    void normalUserCannotCreateMemberProposalsAndInvalidProposalsAreRejected() throws Exception {
        register("proposal_user", "Herbal123", "普通用户");
        UserEntity normalUser = findUser("proposal_user");
        ToolContext normalContext = new ToolContext(Map.of("userId", normalUser.getId()));

        assertThatThrownBy(() -> memberProposalTool.proposeCreateMember(
                "越权会员",
                "13900008888",
                "男",
                30,
                "普通",
                List.of(),
                "",
                normalContext
        ))
                .isInstanceOf(BizException.class)
                .satisfies(error -> assertThat(((BizException) error).getErrorCode())
                        .isEqualTo(ErrorCode.FORBIDDEN));
        assertThatThrownBy(() -> memberProposalTool.proposeUpdateMemberRemark(1L, "越权备注", normalContext))
                .isInstanceOf(BizException.class)
                .satisfies(error -> assertThat(((BizException) error).getErrorCode())
                        .isEqualTo(ErrorCode.FORBIDDEN));

        UserEntity admin = findUser("admin");
        ToolContext adminContext = new ToolContext(Map.of(
                "userId", admin.getId(),
                "sessionId", 10L,
                "messageId", 20L
        ));
        long pendingBefore = pendingActionMapper.selectCount(null);

        assertThatThrownBy(() -> memberProposalTool.proposeCreateMember(
                "错误手机号",
                "12345",
                "",
                null,
                "",
                List.of(),
                "",
                adminContext
        ))
                .isInstanceOf(BizException.class)
                .satisfies(error -> assertThat(((BizException) error).getErrorCode())
                        .isEqualTo(ErrorCode.BAD_REQUEST));
        assertThatThrownBy(() -> memberProposalTool.proposeCreateMember(
                " 张 ",
                "13900005556",
                "",
                null,
                "",
                List.of(),
                "",
                adminContext
        ))
                .isInstanceOf(BizException.class)
                .satisfies(error -> assertThat(((BizException) error).getErrorCode())
                        .isEqualTo(ErrorCode.BAD_REQUEST));
        assertThatThrownBy(() -> memberProposalTool.proposeUpdateMemberRemark(999999L, "备注", adminContext))
                .isInstanceOf(BizException.class)
                .satisfies(error -> assertThat(((BizException) error).getErrorCode())
                        .isEqualTo(ErrorCode.NOT_FOUND));
        assertThatThrownBy(() -> memberProposalTool.proposeUpdateMemberRemark(1L, "备".repeat(501), adminContext))
                .isInstanceOf(BizException.class)
                .satisfies(error -> assertThat(((BizException) error).getErrorCode())
                        .isEqualTo(ErrorCode.BAD_REQUEST));
        ToolContext missingUserContext = new ToolContext(Map.of("sessionId", 11L, "messageId", 21L));
        assertThatThrownBy(() -> memberProposalTool.proposeCreateMember(
                "缺少用户上下文",
                "13900005555",
                "",
                null,
                "",
                List.of(),
                "",
                missingUserContext
        ))
                .isInstanceOf(BizException.class)
                .satisfies(error -> {
                    assertThat(((BizException) error).getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
                    assertThat(error.getMessage()).contains(PendingActionService.MSG_MISSING_CONTEXT);
                });
        ToolContext missingContext = new ToolContext(Map.of("userId", admin.getId()));
        assertThatThrownBy(() -> memberProposalTool.proposeCreateMember(
                "缺少上下文",
                "13900005555",
                "",
                null,
                "",
                List.of(),
                "",
                missingContext
        ))
                .isInstanceOf(BizException.class)
                .satisfies(error -> {
                    assertThat(((BizException) error).getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
                    assertThat(error.getMessage()).contains(PendingActionService.MSG_MISSING_CONTEXT);
                });
        assertThat(pendingActionMapper.selectCount(null)).isEqualTo(pendingBefore);
    }

    @Test
    void memberProposalToolsWorkThroughRegisteredToolCallbacks() throws Exception {
        UserEntity admin = findUser("admin");
        ToolCallback createCallback = Arrays.stream(toolRegistry.getToolCallbacks())
                .filter(callback -> MemberActionTypes.TOOL_PROPOSE_CREATE_MEMBER
                        .equals(callback.getToolDefinition().name()))
                .findFirst()
                .orElseThrow();
        assertThat(createCallback.getToolDefinition().inputSchema()).contains("\"name\"", "\"phone\"", "\"tags\"");

        ToolContext context = new ToolContext(Map.of(
                ToolRegistry.CTX_USER_ID, admin.getId(),
                ToolRegistry.CTX_SESSION_ID, 13L,
                ToolRegistry.CTX_MESSAGE_ID, 23L
        ));
        String rawPhone = "13900006666";
        String toolInput = JsonUtil.toJson(Map.of(
                "name", "回调会员",
                "phone", rawPhone,
                "gender", "女",
                "age", 28,
                "level", "普通",
                "tags", List.of("回调测试"),
                "remark", "通过注册表调用"
        ));
        String toolOutput = createCallback.call(toolInput, context);
        long actionId = ((Number) JsonPath.read(toolOutput, "$.actionId")).longValue();
        assertThat((String) JsonPath.read(toolOutput, "$.status")).isEqualTo("PROPOSED");

        PendingAction action = pendingActionMapper.selectById(actionId);
        assertThat(action.getSessionId()).isEqualTo(13L);
        assertThat(action.getMessageId()).isEqualTo(23L);
        assertThat(action.getPreviewJson()).startsWith("[").doesNotContain(rawPhone);
        assertThat(parsePreview(action.getPreviewJson()))
                .anySatisfy(field -> {
                    assertThat(field.get("label")).isEqualTo("手机号");
                    assertThat(field.get("value")).isEqualTo("139****6666");
                });

        register("callback_user", "Herbal123", "回调普通用户");
        UserEntity normalUser = findUser("callback_user");
        String denied = createCallback.call(JsonUtil.toJson(Map.of(
                "name", "越权回调",
                "phone", "13900005556",
                "gender", "",
                "age", 30,
                "level", "普通",
                "tags", List.of(),
                "remark", ""
        )), new ToolContext(Map.of(
                ToolRegistry.CTX_USER_ID, normalUser.getId(),
                ToolRegistry.CTX_SESSION_ID, 14L,
                ToolRegistry.CTX_MESSAGE_ID, 24L
        )));
        assertThat(denied).contains("工具执行失败", "请稍后重试");
        assertThat(denied).doesNotContain("仅管理员");
        assertThat(memberMapper.selectCount(new QueryWrapper<MemberEntity>().eq("phone", "13900005556"))).isZero();
    }

    @Test
    void createProposalRevalidatesPhoneConflictWhenConfirmed() throws Exception {
        UserEntity admin = findUser("admin");
        ToolContext context = new ToolContext(Map.of(
                "userId", admin.getId(),
                "sessionId", 12L,
                "messageId", 22L
        ));
        String proposal = memberProposalTool.proposeCreateMember(
                "重复手机号",
                "13800000001",
                "",
                null,
                "",
                List.of(),
                "",
                context
        );
        long actionId = ((Number) JsonPath.read(proposal, "$.actionId")).longValue();
        assertThat((String) JsonPath.read(proposal, "$.status")).isEqualTo("PROPOSED");

        assertThatThrownBy(() -> pendingActionService.confirm(actionId, admin.getId()))
                .isInstanceOf(BizException.class)
                .satisfies(error -> assertThat(((BizException) error).getErrorCode())
                        .isEqualTo(ErrorCode.CONFLICT));
        assertThat(pendingActionMapper.selectById(actionId).getStatus()).isEqualTo("FAILED");
    }

    @Test
    void demotedAdminCannotExecuteAnAlreadyProposedMemberAction() throws Exception {
        UserEntity admin = findUser("admin");
        ToolContext context = new ToolContext(Map.of(
                "userId", admin.getId(),
                "sessionId", 11L,
                "messageId", 21L
        ));
        String rawPhone = "13900009999";
        String proposal = memberProposalTool.proposeCreateMember(
                "降权测试",
                rawPhone,
                "",
                null,
                "",
                List.of(),
                "",
                context
        );
        long actionId = ((Number) JsonPath.read(proposal, "$.actionId")).longValue();

        admin.setRole("user");
        userMapper.updateById(admin);

        assertThatThrownBy(() -> pendingActionService.confirm(actionId, admin.getId()))
                .isInstanceOf(BizException.class)
                .satisfies(error -> assertThat(((BizException) error).getErrorCode())
                        .isEqualTo(ErrorCode.FORBIDDEN));
        assertThat(pendingActionMapper.selectById(actionId).getStatus()).isEqualTo("FAILED");
        assertThat(memberMapper.selectCount(new QueryWrapper<MemberEntity>().eq("phone", rawPhone))).isZero();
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
    void initializerKeepsExistingSessionsWhenRotationIsDisabled() throws Exception {
        String token = register("stable_session_user", "Herbal123", "会话稳定用户");
        appInitializer.run(new DefaultApplicationArguments(new String[0]));

        mockMvc.perform(get("/api/user/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("stable_session_user"));
    }

    @Test
    void initializerTreatsDisabledOnlyAdminAsAbsent() throws Exception {
        UserEntity original = findUser("admin");
        int previousVersion = original.getPwdVersion();
        original.setStatus(0);
        userMapper.updateById(original);

        appInitializer.run(new DefaultApplicationArguments(new String[0]));

        UserEntity restored = findUser("admin");
        assertThat(restored).isNotNull();
        assertThat(restored.getRole()).isEqualTo("admin");
        assertThat(restored.getStatus()).isEqualTo(1);
        assertThat(restored.getPwdVersion()).isEqualTo(previousVersion + 1);
        assertThat(passwordEncoder.matches("Admin@12345", restored.getPassword())).isTrue();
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

    private static List<Map<String, Object>> parsePreview(String json) {
        return JsonUtil.parseList(json, new TypeReference<List<Map<String, Object>>>() {
        });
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
