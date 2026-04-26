package io.superfans.meridian.usage.dto;

import io.superfans.meridian.usage.UsageEventEntity;

import java.time.Instant;
import java.util.UUID;

public record UsageEventResponse(
        UUID id,
        String endpoint,
        String method,
        int responseStatus,
        int responseTimeMs,
        long bytesTransferred,
        Instant calledAt,
        Instant recordedAt,
        boolean accepted
) {
    public static UsageEventResponse from(UsageEventEntity e) {
        return new UsageEventResponse(
                e.getId(),
                e.getEndpoint(),
                e.getMethod(),
                e.getResponseStatus(),
                e.getResponseTimeMs(),
                e.getBytesTransferred(),
                e.getCalledAt(),
                e.getRecordedAt(),
                e.isAccepted()
        );
    }
}