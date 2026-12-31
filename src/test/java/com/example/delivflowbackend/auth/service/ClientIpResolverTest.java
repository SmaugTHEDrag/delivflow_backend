package com.example.delivflowbackend.auth.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpResolverTest {

    @Test
    void usesRemoteAddrAndIgnoresForwardedHeaderWhenNoTrustedProxiesConfigured() {
        ClientIpResolver resolver = new ClientIpResolver("");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.25");
        request.addHeader("X-Forwarded-For", "203.0.113.99");

        assertThat(resolver.resolve(request)).isEqualTo("198.51.100.25");
    }

    @Test
    void ignoresSpoofedForwardedHeaderFromUntrustedPeer() {
        ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8,127.0.0.1/32");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.40");
        request.addHeader("X-Forwarded-For", "203.0.113.1");

        assertThat(resolver.resolve(request)).isEqualTo("198.51.100.40");
    }

    @Test
    void resolvesRightmostUntrustedIpBehindTrustedProxies() {
        ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8, 172.16.0.0/12");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.1.2.3");
        // Leftmost entry is attacker-spoofed; 203.0.113.7 is the real client connected to edge proxy 172.16.0.5
        request.addHeader("X-Forwarded-For", "1.2.3.4, 203.0.113.7, 172.16.0.5");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.7");
    }

    @Test
    void fallsBackToRemoteAddrWhenForwardedHeaderContainsMalformedValue() {
        ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.1.2.3");
        request.addHeader("X-Forwarded-For", "not-an-ip");

        assertThat(resolver.resolve(request)).isEqualTo("10.1.2.3");
    }

    @Test
    void supportsIpv6TrustedProxyCidr() {
        ClientIpResolver resolver = new ClientIpResolver("::1/128");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("0:0:0:0:0:0:0:1");
        request.addHeader("X-Forwarded-For", "203.0.113.42");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.42");
    }
}
