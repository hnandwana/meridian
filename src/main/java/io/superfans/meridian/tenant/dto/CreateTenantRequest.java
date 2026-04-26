package io.superfans.meridian.tenant.dto;

import io.superfans.meridian.plan.PlanCode;
import io.superfans.meridian.validation.ValidPlan;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateTenantRequest(

        @NotBlank(message = "name is required")
        @Size(max = 200, message = "name must be 200 characters or fewer")
        String name,

        @NotNull(message = "plan is required")
        @ValidPlan
        PlanCode plan
) {
}