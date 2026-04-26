package io.superfans.meridian.tenant;

import io.superfans.meridian.common.exception.PlanNotFoundException;
import io.superfans.meridian.common.exception.TenantNotFoundException;
import io.superfans.meridian.plan.PlanRepository;
import io.superfans.meridian.plan.dto.PlanResponse;
import io.superfans.meridian.tenant.dto.CreateTenantRequest;
import io.superfans.meridian.tenant.dto.TenantResponse;
import io.superfans.meridian.tenant.dto.UpdateTenantRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

// Handles all tenant lifecycle operations: create, read, update, and plan lookup.
@Service
@Transactional
@RequiredArgsConstructor
public class TenantService {

    private final TenantRepository tenantRepository;
    private final PlanRepository planRepository;

    // Returns the tenant by ID, or throws 404 if not found.
    @Transactional(readOnly = true)
    public TenantResponse getById(UUID tenantId) {
        var tenant = tenantRepository.findById(tenantId).orElseThrow(() -> new TenantNotFoundException(tenantId));
        return TenantResponse.from(tenant);
    }

    // Creates a new tenant with the given name and billing plan.
    public TenantResponse create(CreateTenantRequest request) {
        var plan = planRepository.findByCode(request.plan()).orElseThrow(() -> new PlanNotFoundException(request.plan()));
        var tenant = new TenantEntity();
        tenant.setName(request.name());
        tenant.setPlanEntity(plan);
        return TenantResponse.from(tenantRepository.save(tenant));
    }

    // Updates the tenant's name and/or plan. Fields not provided are left unchanged.
    public TenantResponse update(UUID tenantId, UpdateTenantRequest request) {
        var tenant = tenantRepository.findById(tenantId).orElseThrow(() -> new TenantNotFoundException(tenantId));
        if (request == null) return TenantResponse.from(tenant);
        if (request.name() != null && !request.name().isBlank()) {
            tenant.setName(request.name());
        }
        if (request.plan() != null) {
            var plan = planRepository.findByCode(request.plan()).orElseThrow(() -> new PlanNotFoundException(request.plan()));
            tenant.setPlanEntity(plan);
        }
        return TenantResponse.from(tenantRepository.save(tenant));
    }

    // Returns the current billing plan for the tenant.
    @Transactional(readOnly = true)
    public PlanResponse getPlanFor(UUID tenantId) {
        return PlanResponse.from(tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException(tenantId))
                .getPlanEntity());
    }
}
