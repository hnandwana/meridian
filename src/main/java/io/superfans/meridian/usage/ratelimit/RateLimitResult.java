package io.superfans.meridian.usage.ratelimit;

import java.time.Instant;

// Carries the result of a rate limit check back to the caller.
// minuteResetsAt tells the client when they can try again if they were rejected.
public record RateLimitResult(
        boolean allowed,
        long requestsThisMinute,
        long requestsThisHour,
        long requestsToday,
        Instant minuteResetsAt
) {
}