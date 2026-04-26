package io.superfans.meridian.usage;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.UUID;

public interface UsageEventRepository extends JpaRepository<UsageEventEntity, UUID> {

    Page<UsageEventEntity> findByTenantIdAndCalledAtBetweenOrderByCalledAtDesc(
            UUID tenantId, Instant from, Instant to, Pageable pageable);
}