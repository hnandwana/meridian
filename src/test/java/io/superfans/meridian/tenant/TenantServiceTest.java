package io.superfans.meridian.tenant;

import io.superfans.meridian.common.exception.PlanNotFoundException;
import io.superfans.meridian.common.exception.TenantNotFoundException;
import io.superfans.meridian.plan.PlanCode;
import io.superfans.meridian.plan.PlanEntity;
import io.superfans.meridian.plan.PlanRepository;
import io.superfans.meridian.plan.dto.PlanResponse;
import io.superfans.meridian.tenant.dto.CreateTenantRequest;
import io.superfans.meridian.tenant.dto.TenantResponse;
import io.superfans.meridian.tenant.dto.UpdateTenantRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantServiceTest {

    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private PlanRepository planRepository;
    @InjectMocks
    private TenantService tenantService;

    private PlanEntity growthPlan;

    @BeforeEach
    void setUp() {
        growthPlan = mock(PlanEntity.class);
        lenient().when(growthPlan.getCode()).thenReturn(PlanCode.GROWTH);
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private TenantEntity tenantWithPlan(UUID tenantId, String name, PlanEntity plan) {
        TenantEntity t = new TenantEntity();
        t.setId(tenantId);
        t.setName(name);
        t.setPlanEntity(plan);
        t.setCreatedAt(Instant.now());
        t.setUpdatedAt(Instant.now());
        return t;
    }

    // ── getById ──────────────────────────────────────────────────────────────

    @Test
    void getById_found_returnsTenantResponse() {
        // given
        UUID tenantId = UUID.randomUUID();
        TenantEntity t = tenantWithPlan(tenantId, "Acme", growthPlan);
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(t));

        // when
        TenantResponse resp = tenantService.getById(tenantId);

        // then
        assertThat(resp.id()).isEqualTo(tenantId);
        assertThat(resp.name()).isEqualTo("Acme");
        assertThat(resp.plan()).isEqualTo(PlanCode.GROWTH);
    }

    @Test
    void getById_notFound_throwsTenantNotFoundException() {
        // given
        UUID tenantId = UUID.randomUUID();
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> tenantService.getById(tenantId))
                .isInstanceOf(TenantNotFoundException.class)
                .hasMessageContaining(tenantId.toString());
    }

    // ── create ───────────────────────────────────────────────────────────────

    @Test
    void create_validRequest_savesAndReturnsTenant() {
        // given
        when(planRepository.findByCode(PlanCode.GROWTH)).thenReturn(Optional.of(growthPlan));
        TenantEntity saved = tenantWithPlan(UUID.randomUUID(), "New Tenant", growthPlan);
        when(tenantRepository.save(any(TenantEntity.class))).thenReturn(saved);

        // when
        TenantResponse resp = tenantService.create(new CreateTenantRequest("New Tenant", PlanCode.GROWTH));

        // then
        assertThat(resp.name()).isEqualTo("New Tenant");
        assertThat(resp.plan()).isEqualTo(PlanCode.GROWTH);
        verify(tenantRepository).save(any(TenantEntity.class));
    }

    @Test
    void create_unknownPlan_throwsPlanNotFoundException() {
        // given
        when(planRepository.findByCode(PlanCode.ENTERPRISE)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> tenantService.create(new CreateTenantRequest("X", PlanCode.ENTERPRISE)))
                .isInstanceOf(PlanNotFoundException.class)
                .hasMessageContaining("Unknown plan");
    }

    // ── update ───────────────────────────────────────────────────────────────

    @Test
    void update_nullRequest_returnsUnchangedTenant() {
        // given
        UUID tenantId = UUID.randomUUID();
        TenantEntity existing = tenantWithPlan(tenantId, "Acme", growthPlan);
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(existing));

        // when
        TenantResponse resp = tenantService.update(tenantId, null);

        // then
        assertThat(resp.name()).isEqualTo("Acme");
        assertThat(resp.plan()).isEqualTo(PlanCode.GROWTH);
        verify(planRepository, never()).findByCode(any());
    }

    @Test
    void update_nameOnly_updatesNameLeavesPlanUnchanged() {
        // given
        UUID tenantId = UUID.randomUUID();
        TenantEntity existing = tenantWithPlan(tenantId, "Old Name", growthPlan);
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(existing));
        when(tenantRepository.save(existing)).thenReturn(existing);

        // when
        TenantResponse resp = tenantService.update(tenantId, new UpdateTenantRequest("New Name", null));

        // then
        assertThat(resp.name()).isEqualTo("New Name");
        assertThat(resp.plan()).isEqualTo(PlanCode.GROWTH);
        verify(tenantRepository).save(existing);
        verify(planRepository, never()).findByCode(any());
    }

    @Test
    void update_blankName_doesNotUpdateName() {
        // given
        UUID tenantId = UUID.randomUUID();
        TenantEntity existing = tenantWithPlan(tenantId, "Original", growthPlan);
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(existing));
        when(tenantRepository.save(existing)).thenReturn(existing);

        // when
        TenantResponse resp = tenantService.update(tenantId, new UpdateTenantRequest("   ", null));

        // then
        assertThat(resp.name()).isEqualTo("Original");
        verify(planRepository, never()).findByCode(any());
    }

    @Test
    void update_planOnly_updatesPlanLeavesNameUnchanged() {
        // given
        UUID tenantId = UUID.randomUUID();
        PlanEntity starter = mock(PlanEntity.class);
        lenient().when(starter.getCode()).thenReturn(PlanCode.STARTER);
        TenantEntity existing = tenantWithPlan(tenantId, "Acme", starter);
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(existing));
        when(planRepository.findByCode(PlanCode.GROWTH)).thenReturn(Optional.of(growthPlan));
        when(tenantRepository.save(existing)).thenReturn(existing);

        // when
        TenantResponse resp = tenantService.update(tenantId, new UpdateTenantRequest(null, PlanCode.GROWTH));

        // then
        assertThat(resp.plan()).isEqualTo(PlanCode.GROWTH);
        assertThat(resp.name()).isEqualTo("Acme");
        verify(tenantRepository).save(existing);
    }

    @Test
    void update_unknownPlan_throwsPlanNotFoundException() {
        // given
        UUID tenantId = UUID.randomUUID();
        TenantEntity existing = tenantWithPlan(tenantId, "Acme", growthPlan);
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(existing));
        when(planRepository.findByCode(PlanCode.ENTERPRISE)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> tenantService.update(tenantId, new UpdateTenantRequest(null, PlanCode.ENTERPRISE)))
                .isInstanceOf(PlanNotFoundException.class)
                .hasMessageContaining("Unknown plan");
    }

    @Test
    void update_tenantNotFound_throwsTenantNotFoundException() {
        // given
        UUID tenantId = UUID.randomUUID();
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> tenantService.update(tenantId, new UpdateTenantRequest("X", null)))
                .isInstanceOf(TenantNotFoundException.class);
    }

    // ── getPlanFor ───────────────────────────────────────────────────────────

    @Test
    void getPlanFor_found_returnsPlanResponse() {
        // given
        UUID tenantId = UUID.randomUUID();
        TenantEntity t = tenantWithPlan(tenantId, "Acme", growthPlan);
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(t));

        // when
        PlanResponse resp = tenantService.getPlanFor(tenantId);

        // then
        assertThat(resp).isEqualTo(PlanResponse.from(growthPlan));
    }

    @Test
    void getPlanFor_notFound_throwsTenantNotFoundException() {
        // given
        UUID tenantId = UUID.randomUUID();
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> tenantService.getPlanFor(tenantId))
                .isInstanceOf(TenantNotFoundException.class);
    }
}
