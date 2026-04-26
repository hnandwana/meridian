package io.superfans.meridian.billing;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "billing_job_runs")
@Getter
@Setter
@NoArgsConstructor
public class BillingJobRunEntity {


    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 7)
    private String month;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillingJobStatus status;

    @Column(name = "tenants_total", nullable = false)
    private int tenantsTotal;

    @Column(name = "tenants_succeeded", nullable = false)
    private int tenantsSucceeded;

    @Column(name = "tenants_failed", nullable = false)
    private int tenantsFailed;

    @Column(name = "error_summary", columnDefinition = "TEXT")
    private String errorSummary;
}