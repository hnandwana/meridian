package io.superfans.meridian.tenant;

import io.superfans.meridian.plan.dto.PlanResponse;
import io.superfans.meridian.tenant.dto.CreateTenantRequest;
import io.superfans.meridian.tenant.dto.TenantResponse;
import io.superfans.meridian.tenant.dto.UpdateTenantRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tenants")
@RequiredArgsConstructor
@Tag(name = "Tenants", description = "Manage tenants and their plan subscriptions")
public class TenantController {

    private final TenantService tenantService;

    @Operation(summary = "Get tenant", description = "Retrieve a tenant by their unique ID")
    @GetMapping("/{tenantId}")
    public TenantResponse get(@PathVariable UUID tenantId) {
        return tenantService.getById(tenantId);
    }

    @Operation(summary = "Create tenant", description = "Create a new tenant and assign them a plan")
    @PostMapping
    public ResponseEntity<TenantResponse> create(@Valid @RequestBody CreateTenantRequest request) {
        TenantResponse created = tenantService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @Operation(summary = "Update tenant", description = "Partially update a tenant's name or plan. Omitted fields are left unchanged")
    @PatchMapping("/{tenantId}")
    public TenantResponse update(@PathVariable UUID tenantId,
                                 @Valid @RequestBody(required = false) UpdateTenantRequest request) {
        return tenantService.update(tenantId, request);
    }

    @Operation(summary = "Get tenant plan", description = "Retrieve the tenant's current plan including rate limits and overage rates")
    @GetMapping("/{tenantId}/plan")
    public PlanResponse getPlan(@PathVariable UUID tenantId) {
        return tenantService.getPlanFor(tenantId);
    }
}