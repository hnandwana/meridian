package io.superfans.meridian.usage;

import io.superfans.meridian.common.exception.TenantNotFoundException;
import io.superfans.meridian.plan.PlanCode;
import io.superfans.meridian.plan.PlanEntity;
import io.superfans.meridian.tenant.TenantEntity;
import io.superfans.meridian.tenant.TenantRepository;
import io.superfans.meridian.usage.dto.RecordUsageRequest;
import io.superfans.meridian.usage.ratelimit.RateLimitResult;
import io.superfans.meridian.usage.ratelimit.RateLimiter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
class UsageServiceTest {

    @Mock
    TenantRepository tenantRepository;
    @Mock
    UsageEventRepository usageEventRepository;
    @Mock
    RateLimiter rateLimiter;
    @InjectMocks
    UsageService service;

    @Test
    void recordUsage_persistsEventAndReturnsLimitStatus() {
        // given
        var tenantId = UUID.randomUUID();
        var tenant = tenantWithPlan(tenantId, PlanCode.GROWTH, 100, 10000);
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(rateLimiter.check(eq(tenantId), any(PlanEntity.class), any(Instant.class)))
                .thenReturn(new RateLimitResult(true, 5L, 200L, Instant.now()));

        // when
        var response = service.recordUsage(tenantId, sampleRequest());

        // then — response mirrors the rate-limit result
        assertThat(response.accepted()).isTrue();
        assertThat(response.rateLimitStatus().limitPerMinute()).isEqualTo(100);
        assertThat(response.rateLimitStatus().limitPerDay()).isEqualTo(10000);
        assertThat(response.rateLimitStatus().requestsThisMinute()).isEqualTo(5L);
        assertThat(response.rateLimitStatus().requestsToday()).isEqualTo(200L);

        // then — entity fields are saved correctly
        var captor = ArgumentCaptor.forClass(UsageEventEntity.class);
        verify(usageEventRepository).save(captor.capture());

        var saved = captor.getValue();
        assertThat(saved.getEndpoint()).isEqualTo("/api/v1/documents/search");
        assertThat(saved.getMethod()).isEqualTo("GET");
        assertThat(saved.getResponseStatus()).isEqualTo(200);
        assertThat(saved.getCalledAt()).isEqualTo(Instant.parse("2025-08-01T10:23:44Z"));
        assertThat(saved.isAccepted()).isTrue();
    }

    @Test
    void recordUsage_persistsEventEvenWhenRateLimitRejects() {
        // given
        var tenantId = UUID.randomUUID();
        var tenant = tenantWithPlan(tenantId, PlanCode.STARTER, 20, 1000);
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(rateLimiter.check(any(), any(), any()))
                .thenReturn(new RateLimitResult(false, 21, 500, Instant.now()));

        // when
        var response = service.recordUsage(tenantId, sampleRequest());

        // then — event is persisted even though request was rejected
        assertThat(response.accepted()).isFalse();
        verify(usageEventRepository).save(any(UsageEventEntity.class));
    }

    @Test
    void recordUsage_unknownTenant_throws404() {
        // given
        var tenantId = UUID.randomUUID();
        when(tenantRepository.findById(tenantId)).thenReturn(Optional.empty());

        // when / then
        assertThatThrownBy(() -> service.recordUsage(tenantId, sampleRequest()))
                .isInstanceOf(TenantNotFoundException.class);

        verifyNoInteractions(rateLimiter);
        verifyNoInteractions(usageEventRepository);
    }

    private TenantEntity tenantWithPlan(UUID id, PlanCode code, int perMin, int perDay) {
        var plan = new PlanEntity();
        plan.setCode(code);
        plan.setRequestsPerMinute(perMin);
        plan.setRequestsPerDay(perDay);
        var tenant = new TenantEntity();
        tenant.setId(id);
        tenant.setPlanEntity(plan);
        return tenant;
    }

    private RecordUsageRequest sampleRequest() {
        return new RecordUsageRequest(
                "/api/v1/documents/search",
                "GET",
                200, 142, 4096L,
                Instant.parse("2025-08-01T10:23:44Z")
        );
    }
}