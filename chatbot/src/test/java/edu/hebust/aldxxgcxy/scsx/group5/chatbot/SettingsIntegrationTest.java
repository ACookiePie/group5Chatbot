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
class SettingsIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private org.springframework.jdbc.core.JdbcTemplate db;
    @Test void personalUsageAndSettings() throws Exception {
        String auth="Bearer "+login("admin","admin123");
        long uid=db.queryForObject("select id from sys_user where username='admin'",Long.class);
        db.update("insert into usage_log(user_id,model,total_tokens) values(?, 'fixture', 123),(99999,'fixture',900)",uid);
        db.update("insert into usage_log(user_id,model,total_tokens,request_type) values(?, 'fixture', 700,'demo')",uid);
        mockMvc.perform(get("/api/usage/summary?model=fixture").header("Authorization",auth))
            .andExpect(jsonPath("$.data.tokens").value(123));
        mockMvc.perform(get("/api/usage/logs?model=fixture").header("Authorization",auth))
            .andExpect(jsonPath("$.data.total").value(1));
        mockMvc.perform(put("/api/settings").header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
            .content("""
            {"theme":"dark","active":"","services":[]}
            """)).andExpect(jsonPath("$.data.theme").value("dark"));
    }

    @Autowired private edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.UserModelConfigProvider provider;

    @Test void encryptedKeyBoundaries() throws Exception {
        String auth="Bearer "+login("admin","admin123");
        long uid=db.queryForObject("select id from sys_user where username='admin'",Long.class);
        platform.set("models","""
            [{"name":"sample","label":"test","vision":false,"tools":false}]
            """,uid);
        String body="""
            {"theme":"system","active":"a","services":[{"id":"a","name":"test","baseUrl":"https://1.1.1.1","enabled":true,"model":"sample","key":"%s"}]}
            """;
        String limit="药".repeat(114)+"ab";
        for (String key : java.util.List.of("a".repeat(320),limit)) {
            mockMvc.perform(put("/api/settings").header("Authorization",auth)
                .contentType(MediaType.APPLICATION_JSON).content(body.formatted(key)))
                .andExpect(jsonPath("$.code").value(0));
            assertThat(provider.load(uid).apiKey()).isEqualTo(key);
        }
        for (String key : java.util.List.of("a".repeat(321),limit+"c")) {
            mockMvc.perform(put("/api/settings").header("Authorization",auth)
                .contentType(MediaType.APPLICATION_JSON).content(body.formatted(key)))
                .andExpect(jsonPath("$.code").value(40001));
        }
        assertThat(provider.load(uid).apiKey()).isEqualTo(limit);
    }

    @Test void trimmedContent() throws Exception {
        String auth="Bearer "+login("admin","admin123");
        String name="trim-"+java.util.UUID.randomUUID();
        String herb="""
            {"name":"　%s ","alias":" A ","source":" book "}
            """.formatted(name);
        mockMvc.perform(post("/api/admin/knowledge").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content(herb)).andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(post("/api/admin/knowledge").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content(herb.replace("　"+name+" ",name)))
            .andExpect(status().isConflict());
        Long id=db.queryForObject("select id from herb_knowledge where name=? and alias='A' and source='book'",Long.class,name);
        mockMvc.perform(put("/api/admin/knowledge/"+id).header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content(herb.replace(" A "," B "))).andExpect(jsonPath("$.code").value(0));
        assertThat(db.queryForObject("select alias from herb_knowledge where id=?",String.class,id)).isEqualTo("B");
        String notice="""
            {"title":" %s　","content":" first\\nsecond  "}
            """.formatted(name);
        mockMvc.perform(post("/api/admin/announcements").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content(notice)).andExpect(jsonPath("$.code").value(0));
        assertThat(db.queryForObject("select content from announcement where title=?",String.class,name)).isEqualTo("first\nsecond");
    }

    @Test void modelBinding() throws Exception {
        String auth="Bearer "+login("admin","admin123");
        long uid=db.queryForObject("select id from sys_user where username='admin'",Long.class);
        db.update("insert into platform_config(config_key,config_value) values('models',?) on duplicate key update config_value=values(config_value)",
            """
            [{"name":"sample","label":"test","vision":false,"tools":false},{"name":"other","label":"other","vision":false,"tools":false}]
            """);
        String payload="""
            {"theme":"system","active":"b","services":[
            {"id":"a","name":"first","baseUrl":"https://1.1.1.1","enabled":true,"model":"sample","key":"sample-secret-1111"},
            {"id":"b","name":"second","baseUrl":"https://8.8.8.8","enabled":true,"model":"sample","key":"sample-secret-2222","models":["sample","other"],"options":{"sample":{"alias":"A","params":{"reasoningEffort":"low"}},"other":{"alias":"B","params":{"temperature":0.7,"maxTokens":4096,"contextWindow":8192}}}}]}
            """;
        var response=mockMvc.perform(put("/api/settings").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(jsonPath("$.code").value(0))
            .andReturn().getResponse().getContentAsString();
        assertThat(response).doesNotContain("sample-secret").contains("other");
        mockMvc.perform(put("/api/settings").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content(payload.replace("\"other\"","\"unlisted\"")))
            .andExpect(jsonPath("$.code").value(40001));
        mockMvc.perform(put("/api/settings").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content(payload.replace("sample-secret-2222","")))
            .andExpect(jsonPath("$.code").value(0));
        for(String host : java.util.List.of("127.0.0.1","100.64.0.1","198.18.1.1","192.31.196.1","192.52.193.1","192.175.48.1","0.1.1.1","[::1]")) {
            mockMvc.perform(put("/api/settings").header("Authorization",auth)
                .contentType(MediaType.APPLICATION_JSON).content(payload.replace("1.1.1.1",host)))
                .andExpect(jsonPath("$.code").value(40001));
        }
        assertThat(provider.load(uid).apiKey()).isEqualTo("sample-secret-2222");
        assertThat(provider.load(uid,"other").params().temperature()).isEqualTo(0.7);
        assertThat(provider.load(uid,"other").params().contextWindow()).isEqualTo(8192);
        assertThatThrownBy(() -> provider.load(uid,"custom")).isInstanceOf(BizException.class);
        assertThat(response).contains("\"alias\":\"B\"");
        assertThat(provider.load(uid).params().reasoningEffort()).isEqualTo("low");
        mockMvc.perform(put("/api/settings").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content(payload.replace("\"sample\"","\"custom\"")))
            .andExpect(jsonPath("$.code").value(40001));
    }

    @Test void usageBreakdown() throws Exception {
        String auth="Bearer "+login("admin","admin123");
        long uid=db.queryForObject("select id from sys_user where username='admin'",Long.class);
        for(int i=0;i<22;i++){
            db.update("""
                insert into usage_log(user_id,model,status,request_type,create_time,prompt_tokens,completion_tokens,total_tokens)
                values(?,?,?,?,?,3,2,5)
                """,uid,i==0?"b":"a",i==0?"error":i==1?"aborted":"success",i==0?"tool":"chat",
                i==0?"2025-04-02 23:59:59":"2025-04-01 00:00:00");
        }
        String range="?start=2025-04-01&end=2025-04-02";
        mockMvc.perform(get("/api/usage/summary"+range).header("Authorization",auth))
            .andExpect(jsonPath("$.data.successes").value(20))
            .andExpect(jsonPath("$.data.daily[0].dayKey").value("2025-04-01"))
            .andExpect(jsonPath("$.data.daily[0].prompt").value(63))
            .andExpect(jsonPath("$.data.daily[1].completion").value(2))
            .andExpect(jsonPath("$.data.byModel[0].tokens").value(105))
            .andExpect(jsonPath("$.data.tokens").value(110));
        mockMvc.perform(get("/api/usage/logs"+range+"&page=2").header("Authorization",auth))
            .andExpect(jsonPath("$.data.list.length()").value(2))
            .andExpect(jsonPath("$.data.list[0].createTime").value("2025-04-01T00:00:00"));
        mockMvc.perform(get("/api/usage/summary"+range+"&type=tool&status=error&model=b").header("Authorization",auth))
            .andExpect(jsonPath("$.data.calls").value(1));
    }

    @Test void content() throws Exception {
        String auth="Bearer "+login("admin","admin123");
        mockMvc.perform(post("/api/admin/knowledge").header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
            .content("""
            {"name":"test herb","alias":"","nature":"","meridian":"","category":"a","source":"test","tags":"a|b","status":true}
            """)).andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get("/api/knowledge").header("Authorization",auth)).andExpect(jsonPath("$.data[0].name").value("test herb"));
        mockMvc.perform(post("/api/admin/announcements").header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
            .content("""
            {"title":"test","content":"test","status":false}
            """)).andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get("/api/announcements").header("Authorization",auth))
            .andExpect(jsonPath("$.data[?(@.title=='test')]").isEmpty());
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

    @Test void publicClientRestrictsDestinations() {
        var client=edu.hebust.aldxxgcxy.scsx.group5.chatbot.llm.PublicEndpoint.client(java.time.Duration.ofSeconds(2));
        assertThat(client.followRedirects()).isFalse();
        assertThat(client.followSslRedirects()).isFalse();
        for(String host : java.util.List.of("127.0.0.1","100.64.0.1","198.18.1.1",
                "192.31.196.1","192.52.193.1","192.175.48.1","0.1.1.1")) {
            assertThatThrownBy(() -> client.dns().lookup(host)).isInstanceOf(java.net.UnknownHostException.class);
        }
    }

    @Test void offlineServiceDoesNotBlockAnotherService() throws Exception {
        String auth="Bearer "+login("admin","admin123");
        db.update("update platform_config set config_value=? where config_key='models'",
            "[{\"name\":\"live\",\"label\":\"live\",\"vision\":false,\"tools\":false}]");
        long uid=db.queryForObject("select id from sys_user where username='admin'", Long.class);
        String old="""
            {"theme":"system","active":"a","services":[{"id":"a","name":"old","enabled":true,"baseUrl":"https://old.invalid","key":"stored","model":"gone","models":["gone"]}]}
            """;
        db.update("insert into user_setting(user_id,ai_services) values(?,?) on duplicate key update ai_services=values(ai_services)",uid,old);
        String body="""
            {"theme":"system","active":"b","services":[
              {"id":"a","name":"old","enabled":false,"baseUrl":"https://old.invalid","model":"","models":[]},
              {"id":"b","name":"new","enabled":true,"baseUrl":"https://1.1.1.1","key":"only-test-secret","model":"live","models":["live"]}]}
            """;
        mockMvc.perform(put("/api/settings").header("Authorization",auth).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(jsonPath("$.data.active").value("b"))
            .andExpect(jsonPath("$.data.services[0].enabled").value(false))
            .andExpect(jsonPath("$.data.services[0].models[0]").value("gone"))
            .andExpect(jsonPath("$.data.services[0].key").value(""));
        assertThat(provider.load(uid).model()).isEqualTo("live");
    }

    @Autowired private edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.platform.PlatformConfigService platform;

    @Test void settingsDecouplingAndTruncatedAudit() throws Exception {
        String auth="Bearer "+login("admin","admin123");
        long uid=db.queryForObject("select id from sys_user where username='admin'",Long.class);
        String stale= """
            {"theme":"light","active":"s1","services":[{"id":"s1","name":"stale","baseUrl":"https://192.0.2.1","enabled":true,"key":"old-key","mask":"****","model":"removed","models":["removed"],"options":{"removed":{"alias":"","params":{}}}}]}
            """.trim();
        db.update("insert into user_setting(user_id,theme,ai_services) values(?, 'light', ?) on duplicate key update theme='light', ai_services=values(ai_services)",uid,stale);
        mockMvc.perform(put("/api/settings/theme").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content("{\"theme\":\"dark\"}"))
            .andExpect(jsonPath("$.code").value(0)).andExpect(jsonPath("$.data.theme").value("dark"));
        String payload= """
            {"theme":"dark","active":"s1","services":[{"id":"s1","name":"stale","baseUrl":"https://192.0.2.1","enabled":true,"key":"new-secret-1234","model":"removed","models":["removed"],"options":{"removed":{"alias":"","params":{}}}}]}
            """.trim();
        mockMvc.perform(put("/api/settings").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content(payload))
            .andExpect(jsonPath("$.code").value(40001));
        platform.set("models", """
            [{"name":"removed","label":"removed","vision":false,"tools":false}]
            """.trim(),uid);
        mockMvc.perform(put("/api/settings").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content(payload.replace("192.0.2.1","192.0.2.2")))
            .andExpect(jsonPath("$.code").value(40001));
        mockMvc.perform(put("/api/settings").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content(payload))
            .andExpect(jsonPath("$.code").value(0));
        assertThat(provider.load(uid).apiKey()).isEqualTo("new-secret-1234");

        String big="药".repeat(21800);
        String name="big-"+java.util.UUID.randomUUID();
        mockMvc.perform(post("/api/admin/knowledge").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"%s","source":"fixture","effects":"%s"}
                """.formatted(name,big)))
            .andExpect(jsonPath("$.code").value(0));
        String masked=db.queryForObject("select params_masked from audit_log where module='KNOWLEDGE' and action='CREATE' order by id desc limit 1",String.class);
        assertThat(masked).isNotNull();
        assertThat(masked.length()).isLessThanOrEqualTo(4000);
    }

    @Test void rejectNonAdmin() throws Exception {
        String token=register("herb_"+java.util.UUID.randomUUID().toString().substring(0,8),"Herbal456","Reader");
        for(String path: java.util.List.of("knowledge","announcements")) {
            mockMvc.perform(post("/api/admin/"+path).header("Authorization","Bearer "+token)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        }
    }

    @Test void restoreAndDates() throws Exception {
        String auth="Bearer "+login("admin","admin123");
        String name="herb-"+java.util.UUID.randomUUID();
        String payload="""
            {"name":"%s","source":"fixture","tags":"one"}
            """.formatted(name);
        String path="/api/admin/knowledge";
        mockMvc.perform(post(path).header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
            .content(payload)).andExpect(jsonPath("$.code").value(0));
        Long id=db.queryForObject("select id from herb_knowledge where name=?",Long.class,name);
        mockMvc.perform(delete(path+"/"+id).header("Authorization",auth)).andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(post(path).header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
            .content(payload)).andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get("/api/knowledge/"+id).header("Authorization",auth))
            .andExpect(jsonPath("$.data.name").value(name));
        mockMvc.perform(post("/api/admin/announcements").header("Authorization",auth)
            .contentType(MediaType.APPLICATION_JSON).content("""
            {"title":"%s","content":"test","startTime":"2025-04-01T00:01:02","endTime":"2025-04-02T23:59:59"}
            """.formatted(name))).andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(get("/api/admin/announcements").header("Authorization",auth))
            .andExpect(jsonPath("$.data[?(@.title=='"+name+"')].startTime").value(org.hamcrest.Matchers.hasItem("2025-04-01T00:01:02")));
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
}
