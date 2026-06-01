package com.ximalaya.smallpang.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ximalaya.smallpang.ratelimit.ClientIdentityResolver;
import com.ximalaya.smallpang.ratelimit.EndpointRateLimitMatcher;
import com.ximalaya.smallpang.ratelimit.PerSecondRateLimiter;
import com.ximalaya.smallpang.ratelimit.RateLimitFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitConfig {

    @Bean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(
            EndpointRateLimitMatcher endpointMatcher,
            ClientIdentityResolver clientIdentityResolver,
            PerSecondRateLimiter rateLimiter,
            ObjectMapper objectMapper) {
        FilterRegistrationBean<RateLimitFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new RateLimitFilter(
                endpointMatcher, clientIdentityResolver, rateLimiter, objectMapper));
        registration.addUrlPatterns("/api/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.setName("rateLimitFilter");
        return registration;
    }
}
