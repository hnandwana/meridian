package io.superfans.meridian.usage;

import io.superfans.meridian.common.exception.InvalidRequestException;
import io.superfans.meridian.usage.dto.RecordUsageRequest;
import io.superfans.meridian.usage.dto.RecordUsageResponse;
import io.superfans.meridian.usage.dto.SummaryResponse;
import io.superfans.meridian.usage.dto.UsageEventResponse;
import io.superfans.meridian.usage.summary.UsageSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/usage")
@RequiredArgsConstructor
@Validated
@Tag(name = "Usage", description = "Record and query API usage events")
public class UsageController {

    private final UsageService usageService;
    private final UsageSummaryService usageSummaryService;


    @Operation(summary = "Record a usage event",
            description = "Persists an API usage event for the tenant and returns rate limit status. " +
                    "Returns HTTP 429 if the tenant has exceeded their per-minute or per-day limit.")
    @PostMapping
    public ResponseEntity<RecordUsageResponse> record(
            @PathVariable UUID tenantId,
            @Valid @RequestBody RecordUsageRequest request) {
        var response = usageService.recordUsage(tenantId, request);
        return response.accepted()
                ? ResponseEntity.ok(response)
                : ResponseEntity.status(429).body(response);
    }

    @Operation(summary = "List usage events",
            description = "Returns a paginated list of usage events for the tenant within a date range (UTC), newest first. " +
                    "Example: from=2025-08-01&to=2025-08-31")
    @GetMapping
    public Page<UsageEventResponse> list(
            @PathVariable UUID tenantId,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size) {
        Instant fromInstant = from.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant toInstant = to.atTime(23, 59, 59).toInstant(ZoneOffset.UTC);
        return usageService.listEvents(tenantId, fromInstant, toInstant, page, size);
    }

    @Operation(summary = "Get monthly usage summary",
            description = "Aggregated stats for a tenant for the given month. Cached: 1d for closed months, 60s for current.")
    @GetMapping("/summary")
    public SummaryResponse getSummary(
            @PathVariable UUID tenantId,
            @Parameter(description = "Month to summarise, in YYYY-MM format — e.g. 2025-08")
            @RequestParam String month) {
        YearMonth ym;
        try {
            ym = YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new InvalidRequestException("month must be in format YYYY-MM");
        }
        return usageSummaryService.getMonthlySummary(tenantId, ym);
    }
}