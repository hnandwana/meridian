package io.superfans.meridian.usage.summary;

import io.superfans.meridian.BaseIntegrationTest;
import io.superfans.meridian.plan.PlanCode;
import io.superfans.meridian.usage.dto.SummaryResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SummaryCacheIT extends BaseIntegrationTest {

    @Autowired
    SummaryCache cache;
    @Autowired
    StringRedisTemplate redis;

    @Test
    void putAndGet_roundTripsTheSummary() {
        UUID tenantId = UUID.randomUUID();
        YearMonth month = YearMonth.of(2025, 8);

        cache.put(tenantId, month, sample(tenantId));

        var retrieved = cache.get(tenantId, month);
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().totalRequests()).isEqualTo(100);
        assertThat(retrieved.get().topEndpoints()).hasSize(2);
    }

    @Test
    void closedMonth_getsOneDayTtl() {
        UUID tenantId = UUID.randomUUID();
        YearMonth month = YearMonth.of(2024, 1);

        cache.put(tenantId, month, sample(tenantId));

        Long ttl = redis.getExpire("summary:" + tenantId + ":" + month);
        assertThat(ttl).isGreaterThan(60 * 60 * 12);
        assertThat(ttl).isLessThanOrEqualTo(60 * 60 * 24);
    }

    @Test
    void inFlightMonth_getsShortTtl() {
        UUID tenantId = UUID.randomUUID();
        YearMonth current = YearMonth.now();

        cache.put(tenantId, current, sample(tenantId));

        Long ttl = redis.getExpire("summary:" + tenantId + ":" + current);
        assertThat(ttl).isLessThanOrEqualTo(60).isGreaterThan(0);
    }

    @Test
    void getMissing_returnsEmpty() {
        var result = cache.get(UUID.randomUUID(), YearMonth.of(2025, 8));
        assertThat(result).isEmpty();
    }

    private SummaryResponse sample(UUID tenantId) {
        return new SummaryResponse(
                tenantId, "2025-08", PlanCode.GROWTH,
                100, 100, 0, 200000, 0, BigDecimal.ZERO,
                250, LocalDate.of(2025, 8, 14), 50,
                List.of(
                        new SummaryResponse.EndpointCount("/a", 60L),
                        new SummaryResponse.EndpointCount("/b", 40L)
                )
        );
    }
}