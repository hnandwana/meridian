package io.superfans.meridian.usage.summary;

import io.superfans.meridian.usage.UsageEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Aggregation queries used to build the monthly usage summary.
 * All queries are native SQL.
 */
public interface UsageSummaryRepository extends JpaRepository<UsageEventEntity, UUID> {

    // Total number of events (accepted + rejected) in the given time window.
    @Query(value = """
        SELECT COUNT(*) FROM usage_events
        WHERE tenant_id = :tenantId
          AND called_at >= :from AND called_at <= :to
        """, nativeQuery = true)
    long fetchTotalCount(@Param("tenantId") UUID tenantId,
                         @Param("from") Instant from,
                         @Param("to") Instant to);

    // Number of accepted events in the window — used for overage calculation.
    @Query(value = """
        SELECT COUNT(*) FROM usage_events
        WHERE tenant_id = :tenantId
          AND called_at >= :from AND called_at <= :to
          AND accepted = true
        """, nativeQuery = true)
    long fetchAcceptedCount(@Param("tenantId") UUID tenantId,
                            @Param("from") Instant from,
                            @Param("to") Instant to);

    // 95th percentile response time across accepted events. Returns null if no events exist.
    @Query(value = """
        SELECT COALESCE(
            percentile_cont(0.95) WITHIN GROUP (ORDER BY response_time_ms),
            0
        )
        FROM usage_events
        WHERE tenant_id = :tenantId
          AND called_at >= :from AND called_at <= :to
          AND accepted = true
        """, nativeQuery = true)
    Double fetchP95ResponseTime(@Param("tenantId") UUID tenantId,
                                @Param("from") Instant from,
                                @Param("to") Instant to);

    // The calendar date (YYYY-MM-DD) with the highest number of events. Returns null if no events exist.
    @Query(value = """
        SELECT CAST(called_at AS date)
        FROM usage_events
        WHERE tenant_id = :tenantId
          AND called_at >= :from AND called_at <= :to
        GROUP BY CAST(called_at AS date)
        ORDER BY COUNT(*) DESC
        LIMIT 1
        """, nativeQuery = true)
    String fetchPeakDay(@Param("tenantId") UUID tenantId,
                        @Param("from") Instant from,
                        @Param("to") Instant to);

    // Number of events on the busiest day. Returns 0 if no events exist.
    @Query(value = """
        SELECT COALESCE(MAX(daily_count), 0)
        FROM (
            SELECT COUNT(*) AS daily_count
            FROM usage_events
            WHERE tenant_id = :tenantId
              AND called_at >= :from AND called_at <= :to
            GROUP BY CAST(called_at AS date)
        ) counts
        """, nativeQuery = true)
    long fetchPeakDayCount(@Param("tenantId") UUID tenantId,
                           @Param("from") Instant from,
                           @Param("to") Instant to);

    // Top N endpoints by call count, returned as [endpoint, count] pairs.
    @Query(value = """
        SELECT endpoint, COUNT(*) AS requests
        FROM usage_events
        WHERE tenant_id = :tenantId
          AND called_at >= :from AND called_at <= :to
        GROUP BY endpoint
        ORDER BY requests DESC
        LIMIT :limit
        """, nativeQuery = true)
    List<Object[]> fetchTopEndpoints(@Param("tenantId") UUID tenantId,
                                     @Param("from") Instant from,
                                     @Param("to") Instant to,
                                     @Param("limit") int limit);
}