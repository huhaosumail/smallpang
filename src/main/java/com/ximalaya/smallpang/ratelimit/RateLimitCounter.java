package com.ximalaya.smallpang.ratelimit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "rate_limit_counter", uniqueConstraints = {
        @UniqueConstraint(name = "uk_rate_limit_bucket_window", columnNames = {"bucket_key", "window_second"})
})
public class RateLimitCounter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bucket_key", nullable = false, length = 512)
    private String bucketKey;

    @Column(name = "window_second", nullable = false)
    private long windowSecond;

    @Column(nullable = false)
    private int count;

    protected RateLimitCounter() {
    }

    public RateLimitCounter(String bucketKey, long windowSecond, int count) {
        this.bucketKey = bucketKey;
        this.windowSecond = windowSecond;
        this.count = count;
    }

    public Long getId() {
        return id;
    }

    public String getBucketKey() {
        return bucketKey;
    }

    public long getWindowSecond() {
        return windowSecond;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }
}
