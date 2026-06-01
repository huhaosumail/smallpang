package com.ximalaya.smallpang.controller;

import com.ximalaya.smallpang.dto.ApiResponse;
import com.ximalaya.smallpang.ratelimit.RateLimitCounter;
import com.ximalaya.smallpang.ratelimit.RateLimitCounterRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/debug")
public class RateLimitDebugController {

    private final RateLimitCounterRepository repository;

    public RateLimitDebugController(RateLimitCounterRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/rate-limit-counters")
    public ApiResponse<List<RateLimitCounterView>> listCounters() {
        List<RateLimitCounterView> rows = repository.findAll().stream()
                .map(RateLimitCounterView::from)
                .toList();
        return ApiResponse.ok(rows);
    }

    public record RateLimitCounterView(Long id, String bucketKey, long windowSecond, int count) {
        static RateLimitCounterView from(RateLimitCounter counter) {
            return new RateLimitCounterView(
                    counter.getId(),
                    counter.getBucketKey(),
                    counter.getWindowSecond(),
                    counter.getCount()
            );
        }
    }
}
