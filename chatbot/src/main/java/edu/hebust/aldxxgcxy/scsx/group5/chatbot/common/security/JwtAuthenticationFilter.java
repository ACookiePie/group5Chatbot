package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.web.R;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final ObjectProvider<TokenService> tokenServiceProvider;
    private final ObjectProvider<UserAuthStateProvider> authStateProvider;
    private final TokenEpochService tokenEpochService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (isPublicRequest(request)) {
            chain.doFilter(request, response);
            return;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }
        TokenService tokenService = tokenServiceProvider.getIfAvailable();
        if (tokenService == null) {
            writeError(response, ErrorCode.UNAUTHORIZED);
            return;
        }
        try {
            LoginUser user = tokenService.parse(header.substring(7).trim());
            if (user == null) {
                throw new BizException(ErrorCode.UNAUTHORIZED);
            }
            if (!Objects.equals(user.epoch(), tokenEpochService.currentEpoch())) {
                throw new BizException(ErrorCode.TOKEN_EXPIRED);
            }
            String currentRole = user.role();
            UserAuthStateProvider stateProvider = authStateProvider.getIfAvailable();
            if (stateProvider != null) {
                UserAuthState state = stateProvider.load(user.userId());
                if (state == null || !Objects.equals(state.status(), 1)
                        || !Objects.equals(state.pwdVersion(), user.pwdVersion())) {
                    throw new BizException(ErrorCode.TOKEN_INVALID);
                }
                currentRole = state.role();
            }
            String role = currentRole == null ? "user" : currentRole.toLowerCase(Locale.ROOT);
            String authorityRole = role.toUpperCase(Locale.ROOT);
            LoginUser effectiveUser = new LoginUser(
                    user.userId(), user.username(), role, user.pwdVersion(), user.epoch());
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    effectiveUser, null, List.of(new SimpleGrantedAuthority("ROLE_" + authorityRole)));
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            UserContext.set(effectiveUser);
            try {
                chain.doFilter(request, response);
            } finally {
                UserContext.clear();
            }
        } catch (BizException e) {
            SecurityContextHolder.clearContext();
            writeError(response, e.getErrorCode());
        } catch (Exception e) {
            SecurityContextHolder.clearContext();
            writeError(response, ErrorCode.UNAUTHORIZED);
        }
    }

    private void writeError(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getHttpStatus());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(R.fail(errorCode).toJson());
    }

    private static boolean isPublicRequest(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "/api/auth/login".equals(path)
                || "/api/auth/register".equals(path)
                || "/api/health".equals(path)
                || "/error".equals(path)
                || path.startsWith("/uploads/");
    }
}
