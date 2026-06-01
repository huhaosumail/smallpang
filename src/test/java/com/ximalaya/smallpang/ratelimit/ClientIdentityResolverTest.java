package com.ximalaya.smallpang.ratelimit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIdentityResolverTest {

    private ClientIdentityResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new ClientIdentityResolver();
    }

    @Test
    void prefersSessionIdWhenSessionExists() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession(null, "session-abc");
        request.setSession(session);

        assertThat(resolver.resolve(request)).isEqualTo("session:session-abc");
    }

    @Test
    void fallsBackToXForwardedForWhenNoSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "203.0.113.1, 198.51.100.2");

        assertThat(resolver.resolve(request)).isEqualTo("ip:203.0.113.1");
    }

    @Test
    void fallsBackToXRealIpWhenNoSessionOrForwardedHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Real-IP", "203.0.113.9");

        assertThat(resolver.resolve(request)).isEqualTo("ip:203.0.113.9");
    }

    @Test
    void fallsBackToRemoteAddrWhenNoProxyHeaders() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");

        assertThat(resolver.resolve(request)).isEqualTo("ip:127.0.0.1");
    }
}
