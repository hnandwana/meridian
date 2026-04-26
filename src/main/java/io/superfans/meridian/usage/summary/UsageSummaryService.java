package io.superfans.meridian.usage.summary;

import io.superfans.meridian.common.exception.TenantNotFoundException;
import io.superfans.meridian.tenant.TenantEntity;
import io.superfans.meridian.tenant.TenantRepository;
import io.superfans.meridian.usage.dto.SummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Computes and caches the monthly billing summary for a tenant.
 */
@Service
@RequiredArgsConstructor
public class UsageSummaryService {

    private static final int TOP_ENDPOINTS_LIMIT = 5;

    private final TenantRepository tenantRepository;
    private final UsageSummaryRepository summaryRepository;
    private final SummaryCache cache;


    //Returns the monthly summary, using the cache when available. Falls back to DB if not cached.
    @Transactional(readOnly = true)
    public SummaryResponse getMonthlySummary(UUID tenantId, YearMonth month) {
        TenantEntity tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException(tenantId));

        var cached = cache.get(tenantId, month);
        if (cached.isPresent()) {
            return cached.get();
        }

        SummaryResponse computed = compute(tenant, month);
        cache.put(tenantId, month, computed);
        return computed;
    }

    //Queries the DB to build the full summary: totals, overage, p95 response time, peak day, top endpoints
    private SummaryResponse compute(TenantEntity tenant, YearMonth month) {
        var from = month.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        var to = month.plusMonths(1).atDay(1).atStartOfDay()
                .toInstant(ZoneOffset.UTC).minusNanos(1);

        var tenantId = tenant.getId();
        var plan = tenant.getPlanEntity();

        var total = summaryRepository.fetchTotalCount(tenantId, from, to);
        var accepted = summaryRepository.fetchAcceptedCount(tenantId, from, to);
        var rejected = total - accepted;
        var p95 = summaryRepository.fetchP95ResponseTime(tenantId, from, to);
        var peakDayStr = summaryRepository.fetchPeakDay(tenantId, from, to);
        var peakDayCount = summaryRepository.fetchPeakDayCount(tenantId, from, to);
        var top = summaryRepository.fetchTopEndpoints(tenantId, from, to, TOP_ENDPOINTS_LIMIT);

        var included = plan.getIncludedMonthlyRequests();
        var overage = Math.max(0, accepted - included);
        var overageCharge = plan.getOverageRateUsd()
                .multiply(BigDecimal.valueOf(overage))
                .setScale(2, RoundingMode.HALF_UP);

        return new SummaryResponse(
                tenantId,
                month.toString(),
                plan.getCode(),
                total,
                accepted,
                rejected,
                included,
                overage,
                overageCharge,
                p95 == null ? 0L : Math.round(p95),
                peakDayStr == null ? null : LocalDate.parse(peakDayStr),
                peakDayCount,
                top.stream()
                        .map(row -> new SummaryResponse.EndpointCount(
                                String.valueOf(row[0]),
                                ((Number) row[1]).longValue()))
                        .toList()
        );
    }
}