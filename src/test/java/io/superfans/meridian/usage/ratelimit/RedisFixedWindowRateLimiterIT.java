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
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class RedisFixedWindowRateLimiterIT extends BaseIntegrationTest {

    @Autowired
    RedisFixedWindowRateLimiter limiter;
    @Autowired
    StringRedisTemplate redisTemplate;

    @BeforeEach
    void clean() {
        // Wipe Redis between tests so counter state is fresh
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushDb();
    }

    @AfterEach
    void afterEach() {
        clean();
    }

    @Test
    void singleRequest_isAllowed() {
        UUID tenantId = UUID.randomUUID();
        PlanEntity plan = starterPlan();
        Instant now = Instant.now();

        RateLimitResult result = limiter.check(tenantId, plan, now);

        assertThat(result.allowed()).isTrue();
        assertThat(result.requestsThisMinute()).isEqualTo(1L);
        assertThat(result.requestsToday()).isEqualTo(1L);
    }

    @Test
    void atLimit_lastRequestAllowed_nextRejected() {
        UUID tenantId = UUID.randomUUID();
        PlanEntity plan = starterPlan();   // 20/min, 1000/day
        Instant now = Instant.now();

        for (int i = 1; i <= 20; i++) {
            RateLimitResult r = limiter.check(tenantId, plan, now);
            assertThat(r.allowed()).as("request %d should be allowed", i).isTrue();
        }

        RateLimitResult overage = limiter.check(tenantId, plan, now);
        assertThat(overage.allowed()).isFalse();
        assertThat(overage.requestsThisMinute()).isEqualTo(21L);
    }

    @Test
    void counterIncrementsEvenOnReject() {
        UUID tenantId = UUID.randomUUID();
        PlanEntity plan = starterPlan();
        Instant now = Instant.now();

        // Burn through the limit
        for (int i = 0; i < 20; i++) limiter.check(tenantId, plan, now);

        // Two over-limit requests — counter must keep climbing
        assertThat(limiter.check(tenantId, plan, now).requestsThisMinute()).isEqualTo(21L);
        assertThat(limiter.check(tenantId, plan, now).requestsThisMinute()).isEqualTo(22L);
    }

    @Test
    void differentTenants_haveIndependentCounters() {
        PlanEntity plan = starterPlan();
        Instant now = Instant.now();
        UUID tenantA = UUID.randomUUID();
        UUID tenantB = UUID.randomUUID();

        for (int i = 0; i < 20; i++) limiter.check(tenantA, plan, now);

        // Tenant A is at limit, tenant B should be wide open
        RateLimitResult bResult = limiter.check(tenantB, plan, now);
        assertThat(bResult.allowed()).isTrue();
        assertThat(bResult.requestsThisMinute()).isEqualTo(1L);
    }

    /**
     * Fires 50 threads at the same tenant simultaneously (plan limit: 20/min).
     * Because Redis INCR is atomic, each thread gets a unique counter value;
     * threads 1–20 are accepted, threads 21–50 are rejected — no race conditions.
     */
    @Test
    void underConcurrency_exactlyLimitAccepted() throws Exception {
        // given
        UUID tenantId = UUID.randomUUID();
        PlanEntity plan = starterPlan();   // 20/min
        Instant now = Instant.now();

        int totalThreads = 50;
        int expectedAccepted = 20;

        ExecutorService pool = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(totalThreads);
        AtomicInteger accepted = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();

        // when — release all threads at once
        for (int i = 0; i < totalThreads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    RateLimitResult r = limiter.check(tenantId, plan, now);
                    if (r.allowed()) accepted.incrementAndGet();
                    else rejected.incrementAndGet();
                } catch (InterruptedException ignored) {
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        done.await();
        pool.shutdown();

        // then — exactly the plan limit is accepted, the rest rejected
        assertThat(accepted.get()).isEqualTo(expectedAccepted);
        assertThat(rejected.get()).isEqualTo(totalThreads - expectedAccepted);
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

