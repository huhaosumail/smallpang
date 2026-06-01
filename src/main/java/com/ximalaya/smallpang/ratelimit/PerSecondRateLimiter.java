package com.ximalaya.smallpang.ratelimit;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
public class PerSecondRateLimiter {

    private final RateLimitCounterRepository repository;

    public PerSecondRateLimiter(RateLimitCounterRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public RateLimitDecision tryAcquire(String bucketKey, int limitPerSecond) {
        long windowSecond = Instant.now().getEpochSecond();
        RateLimitCounter counter = findOrCreate(bucketKey, windowSecond);
        counter.setCount(counter.getCount() + 1);
        repository.save(counter);

        if (counter.getCount() <= limitPerSecond) {
            return RateLimitDecision.permit();
        }
        return RateLimitDecision.deny(1);
    }

    private RateLimitCounter findOrCreate(String bucketKey, long windowSecond) {
        return repository.findForUpdate(bucketKey, windowSecond)
                .orElseGet(() -> createCounter(bucketKey, windowSecond));
    }

    private RateLimitCounter createCounter(String bucketKey, long windowSecond) {
        try {
            return repository.saveAndFlush(new RateLimitCounter(bucketKey, windowSecond, 0));
        } catch (DataIntegrityViolationException ex) {
            return repository.findForUpdate(bucketKey, windowSecond)
                    .orElseThrow(() -> ex);
        }
    }

    @Scheduled(fixedRate = 60_000)
    @Transactional
    void evictExpiredWindows() {
        long cutoff = Instant.now().getEpochSecond() - 2;
        repository.deleteByWindowSecondBefore(cutoff);
    }

    public record RateLimitDecision(boolean permitted, long retryAfterSeconds) {

        public static RateLimitDecision permit() {
            return new RateLimitDecision(true, 0);
        }

        public static RateLimitDecision deny(long retryAfterSeconds) {
            return new RateLimitDecision(false, retryAfterSeconds);
        }
    }
}
