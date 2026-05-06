package io.superfans.meridian.usage.dto;

import java.time.Instant;

public record RecordUsageResponse(
        boolean accepted,
        RateLimitStatus rateLimitStatus
) {
    public record RateLimitStatus(
            long requestsThisMinute,
            int limitPerMinute,
            long requestsToday,
            int limitPerDay,
            long limitPerHour,
            int requestsThisHour,
            Instant resetsAt
    ) {
    }
}