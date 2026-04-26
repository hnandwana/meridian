package io.superfans.meridian.usage.dto;

import jakarta.validation.constraints.*;

import java.time.Instant;

public record RecordUsageRequest(
        @NotBlank @Size(max = 500)
        String endpoint,

        @NotBlank @Pattern(regexp = "^[A-Z]+$", message = "method must be uppercase letters")
        @Size(max = 10)
        String method,

        @NotNull @Min(100) @Max(599)
        Integer responseStatus,

        @NotNull @Min(0)
        Integer responseTimeMs,

        @NotNull @Min(0)
        Long bytesTransferred,

        @NotNull
        Instant calledAt
) {
}