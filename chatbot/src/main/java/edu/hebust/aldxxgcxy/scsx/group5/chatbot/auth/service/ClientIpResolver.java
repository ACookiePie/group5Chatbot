package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ClientIpResolver {

    private final Set<String> trustedProxies;

    public ClientIpResolver(
            @Value("${app.security.trusted-proxies:127.0.0.1,::1,0:0:0:0:0:0:0:1}")
            String trustedProxyConfig
    ) {
        this.trustedProxies = Arrays.stream(trustedProxyConfig.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    public String resolve(HttpServletRequest request) {
        String remote = sanitize(request.getRemoteAddr());
        if (!trustedProxies.contains(remote)) {
            return remote;
        }
        String realIp = sanitize(request.getHeader("X-Real-IP"));
        if (!realIp.isEmpty()) {
            return isIpLiteral(realIp) ? realIp : remote;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank()) {
            return remote;
        }
        String[] chain = forwarded.split(",");
        for (int i = chain.length - 1; i >= 0; i--) {
            String candidate = sanitize(chain[i]);
            if (candidate.isEmpty()) {
                return remote;
            }
            if (trustedProxies.contains(candidate)) {
                continue;
            }
            return isIpLiteral(candidate) ? candidate : remote;
        }
        return remote;
    }

    private static boolean isIpLiteral(String value) {
        if (value == null || value.isEmpty() || value.length() > 64) {
            return false;
        }
        boolean hasColon = value.indexOf(':') >= 0;
        if (!hasColon && !value.matches("\\d{1,3}(?:\\.\\d{1,3}){3}")) {
            return false;
        }
        if (hasColon && !value.matches("[0-9a-fA-F:.]+")) {
            return false;
        }
        try {
            InetAddress address = InetAddress.getByName(value);
            return address instanceof Inet4Address || address instanceof Inet6Address;
        } catch (Exception e) {
            return false;
        }
    }

    private static String sanitize(String value) {
        if (value == null) {
            return "";
        }
        String cleaned = value.replace("\r", "").replace("\n", "").trim();
        return cleaned.length() > 64 ? cleaned.substring(0, 64) : cleaned;
    }
}
