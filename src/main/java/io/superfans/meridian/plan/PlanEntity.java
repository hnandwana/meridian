package io.superfans.meridian.plan;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "plans")
@Immutable
@Getter
@Setter
@NoArgsConstructor
public class PlanEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "code", nullable = false, unique = true)
    private PlanCode code;

    @Column(name = "requests_per_minute", nullable = false)
    private int requestsPerMinute;

    @Column(name = "requests_per_day", nullable = false)
    private int requestsPerDay;

    @Column(name = "requests_per_hour", nullable = false)
    private int requestsPerHour;

    @Column(name = "included_monthly_requests", nullable = false)
    private int includedMonthlyRequests;

    @Column(name = "overage_rate_usd", nullable = false, precision = 10, scale = 6)
    private BigDecimal overageRateUsd;
}
