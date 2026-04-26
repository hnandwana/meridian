package io.superfans.meridian.billing;

import io.superfans.meridian.common.exception.InvalidRequestException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Map;


@RestController
@RequestMapping("/actuator/billing")
@RequiredArgsConstructor
@Tag(name = "Billing", description = "Manually trigger the billing job for a given month")
public class BillingActuatorController {

    private final BillingService billingService;

    @Operation(summary = "Run the billing job for a given month",
            description = "Idempotent: re-running for the same month is a no-op for tenants already billed.")
    @PostMapping("/run")
    public Map<String, Object> run(
            @Parameter(description = "Month to bill, in YYYY-MM format — e.g. 2025-08")
            @RequestParam String month) {
        YearMonth ym;
        try {
            ym = YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new InvalidRequestException("month must be in format YYYY-MM");
        }
        var run = billingService.runForMonth(ym);
        return Map.of(
                "jobRunId", run.getId(),
                "month", run.getMonth(),
                "status", run.getStatus(),
                "tenantsTotal", run.getTenantsTotal(),
                "tenantsSucceeded", run.getTenantsSucceeded(),
                "tenantsFailed", run.getTenantsFailed(),
                "startedAt", run.getStartedAt(),
                "finishedAt", run.getFinishedAt()
        );
    }
}