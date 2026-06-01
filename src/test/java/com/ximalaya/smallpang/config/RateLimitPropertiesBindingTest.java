package com.ximalaya.smallpang.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RateLimitPropertiesBindingTest {

    @Autowired
    private RateLimitProperties properties;

    @Test
    void loadsConfiguredEndpointLimits() {
        assertThat(properties.getEndpoints())
                .extracting(RateLimitProperties.EndpointLimit::getEndpoint)
                .containsExactly(
                        "GET /api/products",
                        "GET /api/products/{id}",
                        "POST /api/cart/items"
                );
        assertThat(properties.getEndpoints())
                .extracting(RateLimitProperties.EndpointLimit::getLimit)
                .containsExactly(10, 20, 5);
    }
}
