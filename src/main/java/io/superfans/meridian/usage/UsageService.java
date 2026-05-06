package io.superfans.meridian.usage;

import io.superfans.meridian.common.exception.InvalidRequestException;
import io.superfans.meridian.common.exception.TenantNotFoundException;
import io.superfans.meridian.tenant.TenantRepository;
import io.superfans.meridian.usage.dto.RecordUsageRequest;
import io.superfans.meridian.usage.dto.RecordUsageResponse;
import io.superfans.meridian.usage.dto.UsageEventResponse;
import io.superfans.meridian.usage.ratelimit.RateLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;


//Handles usage event ingestion and event history queries.
@Service
@Transactional
@RequiredArgsConstructor
public class UsageService {

    private final TenantRepository tenantRepository;
    private final UsageEventRepository usageEventRepository;
    private final RateLimiter rateLimiter;

    // Records a usage event for the tenant. Always persists the event — even if the request is rejected by the rate limiter.
    public RecordUsageResponse recordUsage(UUID tenantId, RecordUsageRequest request) {
        var tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException(tenantId));
        var plan = tenant.getPlanEntity();

        var now = Instant.now();

        // Rate limit check — always runs even on reject; rejected events are still persisted per spec.
        var result = rateLimiter.check(tenantId, plan, now);

        // Always persist, regardless of allowed/rejected.
        var event = new UsageEventEntity();
        event.setTenant(tenant);
        event.setEndpoint(request.endpoint());
        event.setMethod(request.method());
        event.setResponseStatus(request.responseStatus());
        event.setResponseTimeMs(request.responseTimeMs());
        event.setBytesTransferred(request.bytesTransferred());
        event.setCalledAt(request.calledAt());
        event.setAccepted(result.allowed());
        usageEventRepository.save(event);

        return new RecordUsageResponse(
                result.allowed(),
                new RecordUsageResponse.RateLimitStatus(
                        result.requestsThisMinute(),
                        plan.getRequestsPerMinute(),
                        result.requestsToday(),
                        plan.getRequestsPerDay(),
                        result.requestsThisHour(),
                        plan.getRequestsPerHour(),
                        result.minuteResetsAt()
                )
        );
    }

    // Returns a paginated list of usage events for the tenant within the given time range.
    @Transactional(readOnly = true)
    public Page<UsageEventResponse> listEvents(UUID tenantId, Instant from, Instant to, int page, int size) {
        if (!tenantRepository.existsById(tenantId)) {
            throw new TenantNotFoundException(tenantId);
        }
        if (from.isAfter(to)) {
            throw new InvalidRequestException("'from' must be before or equal to 'to'");
        }
        return usageEventRepository
                .findByTenantIdAndCalledAtBetweenOrderByCalledAtDesc(tenantId, from, to, PageRequest.of(page, size))
                .map(UsageEventResponse::from);
    }

}