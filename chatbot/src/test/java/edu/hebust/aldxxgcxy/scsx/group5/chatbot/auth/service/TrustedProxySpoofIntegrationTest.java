package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.entity.LoginLogEntity;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.mapper.LoginLogMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TrustedProxySpoofIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LoginLogMapper loginLogMapper;

    @Test
    void forgedForwardedForFromTrustedProxyDoesNotBypassRateLimitOrSpoofLogIp() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"proxy_spoof","password":"Herbal123","nickname":"代理伪造"}
                                """))
                .andExpect(status().isCreated());

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .with(request -> {
                                request.setRemoteAddr("127.0.0.1");
                                return request;
                            })
                            .header("X-Real-IP", "203.0.113.10")
                            .header("X-Forwarded-For", "198.51.100." + i)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"username":"proxy_spoof","password":"Wrong1234"}
                                    """))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login")
                        .with(request -> {
                            request.setRemoteAddr("127.0.0.1");
                            return request;
                        })
                        .header("X-Real-IP", "203.0.113.10")
                        .header("X-Forwarded-For", "198.51.100.99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"proxy_spoof","password":"Herbal123"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(42900));

        LoginLogEntity latest = loginLogMapper.selectOne(new QueryWrapper<LoginLogEntity>()
                .eq("username", "proxy_spoof")
                .eq("result", 0)
                .orderByDesc("id")
                .last("LIMIT 1"));
        assertThat(latest.getIp()).isEqualTo("203.0.113.10");
    }
}
