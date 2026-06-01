package com.ximalaya.smallpang.ratelimit;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RateLimitCounterRepository extends JpaRepository<RateLimitCounter, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM RateLimitCounter c WHERE c.bucketKey = :bucketKey AND c.windowSecond = :windowSecond")
    Optional<RateLimitCounter> findForUpdate(@Param("bucketKey") String bucketKey,
                                             @Param("windowSecond") long windowSecond);

    @Modifying
    @Query("DELETE FROM RateLimitCounter c WHERE c.windowSecond < :cutoff")
    int deleteByWindowSecondBefore(@Param("cutoff") long cutoff);
}
