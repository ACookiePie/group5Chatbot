package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.init;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.TokenEpochService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
@RequiredArgsConstructor
public class AppInitializer implements ApplicationRunner {

    private final TokenEpochService tokenEpochService;
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.init.admin-password:}")
    private String adminPassword;

    @Override
    public void run(ApplicationArguments args) {
        try {
            tokenEpochService.rotate();
            log.info("token_epoch rotated, all old tokens are invalid now");
        } catch (Exception e) {
            log.warn("rotate token_epoch failed: {}", e.getMessage());
        }
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from sys_user where role = 'admin' and deleted = 0", Integer.class);
        if (count != null && count == 0) {
            if (!StringUtils.hasText(adminPassword)) {
                throw new IllegalStateException(
                        "INIT_ADMIN_PASSWORD is required when no active admin account exists");
            }
            jdbcTemplate.update(
                    "insert into sys_user(username, password, nickname, role, status, pwd_version, create_time, update_time, deleted) "
                            + "values(?, ?, ?, 'admin', 1, 0, now(), now(), 0)",
                    "admin", passwordEncoder.encode(adminPassword), "管理员");
            log.info("initial admin account created, username=admin");
        }
    }
}
