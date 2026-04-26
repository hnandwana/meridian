package io.superfans.meridian.usage.ratelimit;

import io.superfans.meridian.plan.PlanEntity;

import java.time.Instant;
import java.util.UUID;

/**
 * Decides whether a tenant's request should be allowed based on their plan limits.
 * The counter increments on every call, including rejected ones, so the count
 * always reflects the true number of attempts — not just the accepted ones.
 */
public interface RateLimiter {
    RateLimitResult check(UUID tenantId, PlanEntity plan, Instant now);
}