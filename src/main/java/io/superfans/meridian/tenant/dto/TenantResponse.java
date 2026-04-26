package io.superfans.meridian.tenant.dto;

import io.superfans.meridian.plan.PlanCode;
import io.superfans.meridian.tenant.TenantEntity;

import java.time.Instant;
import java.util.UUID;

public record TenantResponse(
        UUID id,
        String name,
        PlanCode plan,
        Instant createdAt,
        Instant updatedAt
) {
    public static TenantResponse from(TenantEntity t) {
        return new TenantResponse(t.getId(), t.getName(), t.getPlanEntity().getCode(), t.getCreatedAt(), t.getUpdatedAt());
    }
}