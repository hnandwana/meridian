package io.superfans.meridian.plan.dto;

import io.superfans.meridian.plan.PlanCode;
import io.superfans.meridian.plan.PlanEntity;

import java.math.BigDecimal;

public record PlanResponse(
        PlanCode code,
        int requestsPerMinute,
        int requestsPerDay,
        int requestsPerHours,
        int includedMonthlyRequests,
        BigDecimal overageRateUsd
) {
    public static PlanResponse from(PlanEntity p) {
        return new PlanResponse(
                p.getCode(),
                p.getRequestsPerMinute(),
                p.getRequestsPerDay(),
                p.getRequestsPerHour(),
                p.getIncludedMonthlyRequests(),
                p.getOverageRateUsd()
        );
    }
}