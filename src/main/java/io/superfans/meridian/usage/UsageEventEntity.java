package io.superfans.meridian.usage;

import io.superfans.meridian.tenant.TenantEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "usage_events")
@Getter
@Setter
@NoArgsConstructor
public class UsageEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private TenantEntity tenant;

    @Column(nullable = false, length = 500)
    private String endpoint;

    @Column(nullable = false, length = 10)
    private String method;

    @Column(name = "response_status", nullable = false)
    private int responseStatus;

    @Column(name = "response_time_ms", nullable = false)
    private int responseTimeMs;

    @Column(name = "bytes_transferred", nullable = false)
    private long bytesTransferred;

    @Column(name = "called_at", nullable = false)
    private Instant calledAt;

    @CreatedDate
    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    @Column(nullable = false)
    private boolean accepted;
}