package edu.hebust.aldxxgcxy.scsx.group5.chatbot.auth.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientIpResolverTest {

    private final ClientIpResolver resolver = new ClientIpResolver("127.0.0.1,::1,0:0:0:0:0:0:0:1");

    @Test
    void untrustedRemoteIgnoresForwardingHeaders() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("192.168.1.50");
        request.addHeader("X-Forwarded-For", "203.0.113.9");
        request.addHeader("X-Real-IP", "203.0.113.10");

        assertEquals("192.168.1.50", resolver.resolve(request));
    }

    @Test
    void trustedRemotePrefersValidXRealIpOverForwardedFor() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("X-Forwarded-For", "198.51.100.1");
        request.addHeader("X-Real-IP", "203.0.113.10");

        assertEquals("203.0.113.10", resolver.resolve(request));
    }

    @Test
    void trustedRemoteParsesForwardedForRightToLeftSkippingTrustedProxies() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("X-Forwarded-For", "198.51.100.1, 203.0.113.7, 127.0.0.1");

        assertEquals("203.0.113.7", resolver.resolve(request));
    }

    @Test
    void invalidForwardedOrRealIpFallsBackToRemoteAddress() {
        MockHttpServletRequest badRealIp = new MockHttpServletRequest();
        badRealIp.setRemoteAddr("127.0.0.1");
        badRealIp.addHeader("X-Real-IP", "not-an-ip");
        assertEquals("127.0.0.1", resolver.resolve(badRealIp));

        MockHttpServletRequest badForwarded = new MockHttpServletRequest();
        badForwarded.setRemoteAddr("127.0.0.1");
        badForwarded.addHeader("X-Forwarded-For", "203.0.113.7, not-an-ip");
        assertEquals("127.0.0.1", resolver.resolve(badForwarded));
    }

    @Test
    void supportsIpv6LiteralFromTrustedProxy() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("::1");
        request.addHeader("X-Forwarded-For", "2001:db8::1");

        assertEquals("2001:db8::1", resolver.resolve(request));
    }
}
