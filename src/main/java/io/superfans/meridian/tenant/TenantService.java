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

@Service
@Transactional
@RequiredArgsConstructor
public class TenantService {

    private final TenantRepository tenantRepository;
    private final PlanRepository planRepository;

    @Transactional(readOnly = true)
    public TenantResponse getById(UUID tenantId) {
        var tenant = tenantRepository.findById(tenantId).orElseThrow(() -> new TenantNotFoundException(tenantId));
        return TenantResponse.from(tenant);
    }

    public TenantResponse create(CreateTenantRequest request) {
        var plan = planRepository.findByCode(request.plan()).orElseThrow(() -> new PlanNotFoundException(request.plan()));
        var tenant = new TenantEntity();
        tenant.setName(request.name());
        tenant.setPlanEntity(plan);
        return TenantResponse.from(tenantRepository.save(tenant));
    }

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

    @Transactional(readOnly = true)
    public PlanResponse getPlanFor(UUID tenantId) {
        return PlanResponse.from(tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException(tenantId))
                .getPlanEntity());
    }
}
