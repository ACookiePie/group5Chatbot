package edu.hebust.aldxxgcxy.scsx.group5.chatbot.support;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.TokenEpochService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.TokenService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.UserAuthState;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.UserAuthStateProvider;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * 测试用鉴权桩：token 形如 test-{userId}-{role}，让 3 号模块在 1 号 JWT 实现合入 main 前可独立联调。
 */
@TestConfiguration
public class TestTokenConfig {

    @Bean
    @Primary
    public TokenService tokenService(TokenEpochService tokenEpochService) {
        return token -> {
            if (token == null || !token.startsWith("test-")) {
                throw new BizException(ErrorCode.UNAUTHORIZED);
            }
            String[] parts = token.split("-");
            if (parts.length < 3) {
                throw new BizException(ErrorCode.UNAUTHORIZED);
            }
            long userId;
            try {
                userId = Long.parseLong(parts[1]);
            } catch (NumberFormatException e) {
                throw new BizException(ErrorCode.UNAUTHORIZED);
            }
            String role = parts[2];
            return new LoginUser(userId, "test-user-" + userId, role, 0, tokenEpochService.currentEpoch());
        };
    }

    @Bean
    @Primary
    public UserAuthStateProvider userAuthStateProvider() {
        return userId -> new UserAuthState(1, 0);
    }
}
