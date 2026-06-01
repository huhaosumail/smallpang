package com.ximalaya.smallpang.ratelimit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class PerSecondRateLimiterTest {

    @Autowired
    private PerSecondRateLimiter limiter;

    @Autowired
    private RateLimitCounterRepository repository;

    @BeforeEach
    void clearCounters() {
        repository.deleteAll();
    }

    @Test
    void allowsRequestsUpToLimitPerSecond() {
        String bucket = uniqueBucket("allows");

        for (int i = 0; i < 3; i++) {
            assertThat(limiter.tryAcquire(bucket, 3).permitted()).isTrue();
        }
        assertThat(limiter.tryAcquire(bucket, 3).permitted()).isFalse();
    }

    @Test
    void deniedDecisionIncludesRetryAfter() {
        String bucket = uniqueBucket("denied");
        limiter.tryAcquire(bucket, 1);

        var decision = limiter.tryAcquire(bucket, 1);
        assertThat(decision.permitted()).isFalse();
        assertThat(decision.retryAfterSeconds()).isEqualTo(1);
    }

    @Test
    void isolatesBucketsByClientAndEndpoint() {
        assertThat(limiter.tryAcquire(uniqueBucket("client-a-products"), 1).permitted()).isTrue();
        assertThat(limiter.tryAcquire(uniqueBucket("client-b-products"), 1).permitted()).isTrue();
        assertThat(limiter.tryAcquire(uniqueBucket("client-a-cart", "POST /api/cart/items"), 1).permitted()).isTrue();
    }

    private static String uniqueBucket(String name) {
        return uniqueBucket(name, "GET /api/products");
    }

    private static String uniqueBucket(String name, String endpoint) {
        return name + "-" + UUID.randomUUID() + "|" + endpoint;
    }
}
