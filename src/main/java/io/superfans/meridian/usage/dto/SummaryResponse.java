package io.superfans.meridian.usage.dto;

import io.superfans.meridian.plan.PlanCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record SummaryResponse(
        UUID tenantId,
        String month,
        PlanCode plan,
        long totalRequests,
        long acceptedRequests,
        long rejectedRequests,
        long includedRequests,
        long overageRequests,
        BigDecimal estimatedOverageCharge,
        long p95ResponseTimeMs,
        LocalDate peakUsageDay,
        long peakUsageDayRequests,
        List<EndpointCount> topEndpoints
) {
    public record EndpointCount(String endpoint, long requests) {}
}