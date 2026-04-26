package io.superfans.meridian.tenant.dto;

import io.superfans.meridian.plan.PlanCode;
import io.superfans.meridian.validation.ValidPlan;
import jakarta.validation.constraints.Size;

public record UpdateTenantRequest(

        @Size(max = 200, message = "name must be 200 characters or fewer")
        String name,

        @ValidPlan
        PlanCode plan
) {
}