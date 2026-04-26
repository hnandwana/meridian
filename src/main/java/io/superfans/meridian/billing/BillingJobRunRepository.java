package io.superfans.meridian.billing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface BillingJobRunRepository extends JpaRepository<BillingJobRunEntity, UUID> {
}