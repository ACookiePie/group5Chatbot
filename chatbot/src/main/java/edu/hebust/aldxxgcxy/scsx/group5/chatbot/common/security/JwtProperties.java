package edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String issuer, String secretBase64, Duration accessTokenTtl) {
}
