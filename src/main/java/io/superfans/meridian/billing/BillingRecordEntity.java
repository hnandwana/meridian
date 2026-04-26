package io.superfans.meridian.billing;

import io.superfans.meridian.plan.PlanCode;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "billing_records")
@Getter
@Setter
@NoArgsConstructor
public class BillingRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(nullable = false, length = 7)
    private String month;

    @Enumerated(EnumType.STRING)
    @Column(name = "plan_code", nullable = false)
    private PlanCode planCode;

    @Column(name = "accepted_requests", nullable = false)
    private long acceptedRequests;

    @Column(name = "included_requests", nullable = false)
    private long includedRequests;

    @Column(name = "overage_requests", nullable = false)
    private long overageRequests;

    @Column(name = "overage_charge_usd", nullable = false, precision = 12, scale = 4)
    private BigDecimal overageChargeUsd;

    @Column(name = "job_run_id", nullable = false)
    private UUID jobRunId;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}