package com.ximalaya.smallpang.ratelimit;

import com.ximalaya.smallpang.config.RateLimitProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EndpointRateLimitMatcherTest {

    private EndpointRateLimitMatcher matcher;

    @BeforeEach
    void setUp() {
        RateLimitProperties properties = new RateLimitProperties();
        properties.setEndpoints(List.of(
                endpoint("GET /api/products", 10),
                endpoint("GET /api/products/{id}", 20),
                endpoint("POST /api/cart/items", 5)
        ));
        matcher = new EndpointRateLimitMatcher(properties);
    }

    @Test
    void matchesExactListEndpoint() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products");

        var rule = matcher.match(request);

        assertThat(rule).isPresent();
        assertThat(rule.get().configKey()).isEqualTo("GET /api/products");
        assertThat(rule.get().limitPerSecond()).isEqualTo(10);
    }

    @Test
    void matchesPathVariableEndpoint() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/products/42");

        var rule = matcher.match(request);

        assertThat(rule).isPresent();
        assertThat(rule.get().configKey()).isEqualTo("GET /api/products/{id}");
        assertThat(rule.get().limitPerSecond()).isEqualTo(20);
    }

    @Test
    void returnsEmptyForUnconfiguredEndpoint() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/health");

        assertThat(matcher.match(request)).isEmpty();
    }

    private static RateLimitProperties.EndpointLimit endpoint(String endpoint, int limit) {
        RateLimitProperties.EndpointLimit config = new RateLimitProperties.EndpointLimit();
        config.setEndpoint(endpoint);
        config.setLimit(limit);
        return config;
    }
}
