package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.LoginUser;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.TokenEpochService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security.TokenService;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtTokenService implements TokenService {

    private final SecretKey key;
    private final Duration ttl;
    private final TokenEpochService tokenEpochService;

    public JwtTokenService(
            @Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.expire-hours:24}") long expireHours,
            TokenEpochService tokenEpochService
    ) {
        byte[] secretBytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalStateException("app.jwt.secret must contain at least 32 bytes");
        }
        if (expireHours <= 0) {
            throw new IllegalStateException("app.jwt.expire-hours must be positive");
        }
        this.key = Keys.hmacShaKeyFor(secretBytes);
        this.ttl = Duration.ofHours(expireHours);
        this.tokenEpochService = tokenEpochService;
    }

    public IssuedToken issue(UserEntity user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(ttl);
        String token = Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("username", user.getUsername())
                .claim("role", user.getRole())
                .claim("pwdVersion", user.getPwdVersion())
                .claim("epoch", tokenEpochService.currentEpoch())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(key)
                .compact();
        return new IssuedToken(token, expiresAt);
    }

    @Override
    public LoginUser parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return new LoginUser(
                    Long.parseLong(claims.getSubject()),
                    claims.get("username", String.class),
                    claims.get("role", String.class),
                    claims.get("pwdVersion", Integer.class),
                    claims.get("epoch", String.class)
            );
        } catch (ExpiredJwtException e) {
            throw new BizException(ErrorCode.TOKEN_EXPIRED);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
    }

    public record IssuedToken(String token, Instant expiresAt) {
    }
}
