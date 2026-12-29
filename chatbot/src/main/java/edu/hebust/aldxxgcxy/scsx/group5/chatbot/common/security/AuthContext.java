package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BusinessException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class AuthContext {

    private AuthContext() {
    }

    public static AuthPrincipal current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return principal;
    }

    public static boolean isAdmin() {
        return "ADMIN".equals(current().role());
    }
}
