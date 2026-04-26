package io.superfans.meridian.billing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

public interface BillingRecordRepository extends JpaRepository<BillingRecordEntity, UUID> {

    // Inserts a billing record. If one already exists for (tenant_id, month), the insert is silently skipped.
    // Returns 1 if inserted, 0 if skipped. Native SQL because JPQL has no INSERT ... ON CONFLICT.
    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO billing_records (
                id, tenant_id, month, plan_code,
                accepted_requests, included_requests, overage_requests, overage_charge_usd,
                job_run_id, created_at
            )
            VALUES (
                gen_random_uuid(), :tenantId, :month, :planCode,
                :accepted, :included, :overage, :charge,
                :jobRunId, now()
            )
            ON CONFLICT (tenant_id, month) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("tenantId") UUID tenantId,
            @Param("month") String month,
            @Param("planCode") String planCode,
            @Param("accepted") long accepted,
            @Param("included") long included,
            @Param("overage") long overage,
            @Param("charge") BigDecimal charge,
            @Param("jobRunId") UUID jobRunId
    );
}