package io.superfans.meridian.usage.ratelimit;

import io.superfans.meridian.plan.PlanEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Rate limiter backed by Redis using a fixed-window algorithm.
 * Two counters are kept per tenant:
 * rl:{tenantId}:m:{epochMinute}  — resets every minute
 * rl:{tenantId}:d:{epochDay}     — resets every day (midnight UTC)
 * A request is rejected if either counter exceeds the plan's limit.
 */
@Slf4j
@Primary
@Component
@RequiredArgsConstructor
public class RedisFixedWindowRateLimiter implements RateLimiter {

    private static final String KEY_PREFIX = "rl";
    private static final Duration MINUTE_TTL = Duration.ofSeconds(60);
    private static final Duration DAY_TTL = Duration.ofDays(1);
    private static final Duration HOUR_TTL = Duration.ofHours(1);


    private final StringRedisTemplate redis;

    // Increments both counters and checks them against the plan limits.
    @Override
    public RateLimitResult check(UUID tenantId, PlanEntity plan, Instant now) {
        try {
            long minuteCount = incrementWithTtl(minuteKey(tenantId, now), MINUTE_TTL);
            long dayCount = incrementWithTtl(dayKey(tenantId, now), DAY_TTL);
            long hourCount = incrementWithTtl(hourKey(tenantId, now), HOUR_TTL);
            boolean allowed = minuteCount <= plan.getRequestsPerMinute()
                    && dayCount <= plan.getRequestsPerDay() && hourCount <= plan.getRequestsPerHour();

            return new RateLimitResult(
                    allowed,
                    minuteCount,
                    hourCount,
                    dayCount,
                    nextMinuteBoundary(now)
            );
        } catch (Exception e) {
            // Redis is down — allow the request and log so the outage is visible in monitoring.
            log.error("Rate limiter unavailable, failing open for tenant {}", tenantId, e);
            return new RateLimitResult(true, 0L, 0L, 0L, nextMinuteBoundary(now));
        }
    }

    // Atomically increments the key. Sets the TTL only on first hit so it doesn't keep refreshing.
    private long incrementWithTtl(String key, Duration ttl) {
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redis.expire(key, ttl);
        }
        return count == null ? 0L : count;
    }

    // Key for the per-minute window. Each new minute produces a new key.
    private static String minuteKey(UUID tenantId, Instant now) {
        long epochMinute = now.getEpochSecond() / 60;
        return KEY_PREFIX + ":" + tenantId + ":m:" + epochMinute;
    }

    // Key for the per hour window. Each hour will have a new key
    private static String hourKey(UUID tenantId, Instant now) {
        long epochHours = now.getEpochSecond() / 3600;
        return KEY_PREFIX + ":" + tenantId + ":h:" + epochHours;
    }

    // Key for the per-day window. Resets at midnight UTC.
    private static String dayKey(UUID tenantId, Instant now) {
        long epochDay = now.atOffset(ZoneOffset.UTC).toLocalDate().toEpochDay();
        return KEY_PREFIX + ":" + tenantId + ":d:" + epochDay;
    }

    // Returns the start of the next minute — used as the reset time in the response.
    private static Instant nextMinuteBoundary(Instant now) {
        return now.truncatedTo(ChronoUnit.MINUTES).plus(Duration.ofMinutes(1));
    }
}