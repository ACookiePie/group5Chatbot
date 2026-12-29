package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.mapper.LoginLogMapper;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class LoginAttemptService {

    private final LoginLogMapper loginLogMapper;
    private final int maxFailures;
    private final int windowSeconds;

    public LoginAttemptService(
            LoginLogMapper loginLogMapper,
            @Value("${app.security.login-max-failures:10}") int maxFailures,
            @Value("${app.security.login-failure-window-seconds:60}") int windowSeconds
    ) {
        this.loginLogMapper = loginLogMapper;
        this.maxFailures = Math.max(maxFailures, 1);
        this.windowSeconds = Math.max(windowSeconds, 1);
    }

    public void checkAllowed(String username, String ip) {
        LocalDateTime since = LocalDateTime.now().minusSeconds(windowSeconds);
        int failures = loginLogMapper.countRecentFailures(username, ip, since);
        if (failures >= maxFailures) {
            throw new BizException(ErrorCode.RATE_LIMITED, "登录失败次数过多，请稍后再试");
        }
    }
}
