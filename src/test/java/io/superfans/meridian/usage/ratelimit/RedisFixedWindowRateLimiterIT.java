package io.superfans.meridian.usage.ratelimit;


import io.superfans.meridian.BaseIntegrationTest;
import io.superfans.meridian.plan.PlanCode;
import io.superfans.meridian.plan.PlanEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RedisFixedWindowRateLimiterIT extends BaseIntegrationTest {

    @Autowired
    RedisFixedWindowRateLimiter limiter;
    @Autowired
    StringRedisTemplate redisTemplate;

    @BeforeEach
    void clean() {
        // Wipe Redis before each test so counter state is fresh
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushDb();
    }

    @AfterEach
    void afterEach() {
        clean();
    }

    @Test
    void singleRequest_isAllowed() {
        // Given
        UUID tenantId = UUID.randomUUID();
        PlanEntity plan = starterPlan();
        Instant now = Instant.now();

        // When
        RateLimitResult result = limiter.check(tenantId, plan, now);

        // Then
        assertThat(result.allowed()).isTrue();
        assertThat(result.requestsThisMinute()).isEqualTo(1L);
        assertThat(result.requestsToday()).isEqualTo(1L);
    }

    @Test
    void atLimit_lastRequestAllowed_nextRejected() {
        // Given - starter plan allows 20/min
        UUID tenantId = UUID.randomUUID();
        PlanEntity plan = starterPlan();
        Instant now = Instant.now();

        // When - send exactly 20 requests
        for (int i = 1; i <= 20; i++) {
            RateLimitResult r = limiter.check(tenantId, plan, now);
            assertThat(r.allowed()).as("request %d should be allowed", i).isTrue();
        }

        // Then - 21st request is rejected
        RateLimitResult overage = limiter.check(tenantId, plan, now);
        assertThat(overage.allowed()).isFalse();
        assertThat(overage.requestsThisMinute()).isEqualTo(21L);
    }

    @Test
    void counterIncrementsEvenOnReject() {
        // Given - limit already reached
        UUID tenantId = UUID.randomUUID();
        PlanEntity plan = starterPlan();
        Instant now = Instant.now();
        for (int i = 0; i < 20; i++) limiter.check(tenantId, plan, now);

        // When / Then - counter keeps climbing even after rejection
        assertThat(limiter.check(tenantId, plan, now).requestsThisMinute()).isEqualTo(21L);
        assertThat(limiter.check(tenantId, plan, now).requestsThisMinute()).isEqualTo(22L);
    }

    @Test
    void differentTenants_haveIndependentCounters() {
        // Given - tenant A has reached its limit
        PlanEntity plan = starterPlan();
        Instant now = Instant.now();
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();
        for (int i = 0; i < 20; i++) limiter.check(tenantA, plan, now);

        // When - tenant B makes a request
        RateLimitResult bResult = limiter.check(tenantB, plan, now);

        // Then - tenant B is not affected by tenant A's counter
        assertThat(bResult.allowed()).isTrue();
        assertThat(bResult.requestsThisMinute()).isEqualTo(1L);
    }

    @Test
    void underConcurrency_exactlyLimitAccepted() throws Exception {
        UUID tenantId = UUID.randomUUID();
        PlanEntity plan = starterPlan();   // 20/min
        Instant now = Instant.now();

        // Fire 50 parallel requests using virtual threads
        List<RateLimitResult> results = new ArrayList<>();
        Thread[] threads = new Thread[50];

        for (int i = 0; i < 50; i++) {
            threads[i] = Thread.startVirtualThread(() -> {
                RateLimitResult r = limiter.check(tenantId, plan, now);
                synchronized (results) {
                    results.add(r);
                }
            });
        }
        for (Thread t : threads) t.join();
        long accepted = results.stream().filter(RateLimitResult::allowed).count();
        long rejected = results.stream().filter(r -> !r.allowed()).count();
        assertThat(accepted).isEqualTo(20);
        assertThat(rejected).isEqualTo(30);
    }

    private PlanEntity starterPlan() {
        PlanEntity plan = new PlanEntity();
        plan.setCode(PlanCode.STARTER);
        plan.setRequestsPerMinute(20);
        plan.setRequestsPerDay(1000);
        plan.setIncludedMonthlyRequests(25000);
        plan.setOverageRateUsd(new BigDecimal("0.002"));
        return plan;
    }
}
