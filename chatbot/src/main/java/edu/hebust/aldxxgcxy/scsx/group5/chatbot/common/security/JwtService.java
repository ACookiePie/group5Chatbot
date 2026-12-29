package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.user.entity.UserEntity;
import org.springframework.stereotype.Component;

import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtService {

    public static final String DEFAULT_ISSUER = "group5-chatbot";
    public static final Duration DEFAULT_TTL = Duration.ofHours(2);

    private final String issuer;
    private final Duration accessTokenTtl;
    private final JWSSigner signer;
    private final JWSVerifier verifier;

    public JwtService(JwtProperties properties) {
        this.issuer = hasText(properties.issuer()) ? properties.issuer() : DEFAULT_ISSUER;
        this.accessTokenTtl = properties.accessTokenTtl() == null ? DEFAULT_TTL : properties.accessTokenTtl();
        if (accessTokenTtl.isZero() || accessTokenTtl.isNegative()) {
            throw new IllegalStateException("app.jwt.access-token-ttl must be positive");
        }
        byte[] key = decodeSecret(properties.secretBase64());
        if (key.length < 32) {
            throw new IllegalStateException("app.jwt.secret-base64 must decode to at least 32 bytes");
        }
        try {
            this.signer = new MACSigner(key);
            this.verifier = new MACVerifier(key);
        } catch (JOSEException ex) {
            throw new IllegalStateException("Unable to initialize JWT signing key", ex);
        }
    }

    public IssuedToken issue(UserEntity user) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(accessTokenTtl);
        try {
            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                    .issuer(issuer)
                    .subject(String.valueOf(user.getId()))
                    .issueTime(Date.from(issuedAt))
                    .expirationTime(Date.from(expiresAt))
                    .jwtID(UUID.randomUUID().toString())
                    .claim("username", user.getUsername())
                    .claim("role", user.getRole().name())
                    .claim("ver", user.getTokenVersion())
                    .build();
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.HS256).type(JOSEObjectType.JWT).build(),
                    claims
            );
            jwt.sign(signer);
            return new IssuedToken(jwt.serialize(), expiresAt);
        } catch (JOSEException ex) {
            throw new IllegalStateException("Unable to sign JWT", ex);
        }
    }

    public TokenClaims parse(String token) {
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm()) || !jwt.verify(verifier)) {
                throw new InvalidTokenException();
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            Date expiration = claims.getExpirationTime();
            if (!issuer.equals(claims.getIssuer()) || expiration == null || expiration.toInstant().isBefore(Instant.now())) {
                throw new InvalidTokenException();
            }
            Object versionClaim = claims.getClaim("ver");
            if (!(versionClaim instanceof Number versionNumber)
                    || claims.getSubject() == null
                    || claims.getClaim("username") == null) {
                throw new InvalidTokenException();
            }
            return new TokenClaims(
                    Long.parseLong(claims.getSubject()),
                    claims.getStringClaim("username"),
                    claims.getStringClaim("role"),
                    versionNumber.intValue()
            );
        } catch (ParseException | JOSEException | NumberFormatException | IllegalStateException ex) {
            throw new InvalidTokenException();
        }
    }

    private static byte[] decodeSecret(String secretBase64) {
        if (!hasText(secretBase64)) {
            throw new IllegalStateException("app.jwt.secret-base64 is required");
        }
        try {
            return Base64.getDecoder().decode(secretBase64.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("app.jwt.secret-base64 is not valid Base64", ex);
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public record IssuedToken(String token, Instant expiresAt) {
    }

    public record TokenClaims(Long userId, String username, String role, int tokenVersion) {
    }

    public static class InvalidTokenException extends RuntimeException {
        public InvalidTokenException() {
            super("Invalid JWT");
        }
    }
}
