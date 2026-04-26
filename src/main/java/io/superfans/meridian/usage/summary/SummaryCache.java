package io.superfans.meridian.usage.summary;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.superfans.meridian.usage.dto.SummaryResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

/**
 * Redis cache for monthly usage summaries.
 *
 * TTL strategy:
 *   - Past months:    1 day    (data is final; recomputing is cheap, so a long TTL adds little value)
 *   - Current month:  60 seconds (data is still arriving)
 *
 * Any Redis error is logged and treated as a cache miss — the endpoint
 * falls back to computing the summary from the database.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SummaryCache {

    private static final String KEY_PREFIX = "summary";
    private static final Duration TTL_CLOSED = Duration.ofDays(1);
    private static final Duration TTL_IN_FLIGHT = Duration.ofSeconds(60);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    // Returns the cached summary for the given tenant and month, or empty if not cached.
    public Optional<SummaryResponse> get(UUID tenantId, YearMonth month) {
        try {
            String json = redis.opsForValue().get(key(tenantId, month));
            if (json == null) return Optional.empty();
            return Optional.of(objectMapper.readValue(json, SummaryResponse.class));
        } catch (Exception e) {
            log.warn("Summary cache read failed; treating as miss for tenant {} month {}", tenantId, month, e);
            return Optional.empty();
        }
    }

    // Serialises and stores the summary with the appropriate TTL.
    public void put(UUID tenantId, YearMonth month, SummaryResponse summary) {
        try {
            String json = objectMapper.writeValueAsString(summary);
            Duration ttl = isClosed(month) ? TTL_CLOSED : TTL_IN_FLIGHT;
            redis.opsForValue().set(key(tenantId, month), json, ttl);
        } catch (JsonProcessingException e) {
            log.error("Summary serialization failed; not caching", e);
        } catch (Exception e) {
            log.warn("Summary cache write failed for tenant {} month {}", tenantId, month, e);
        }
    }

    // Cache key format: summary:{tenantId}:{YYYY-MM}
    private static String key(UUID tenantId, YearMonth month) {
        return KEY_PREFIX + ":" + tenantId + ":" + month;
    }

    // A month is closed once it is no longer the current UTC month.
    private static boolean isClosed(YearMonth month) {
        return month.isBefore(YearMonth.from(LocalDate.now(ZoneOffset.UTC)));
    }
}