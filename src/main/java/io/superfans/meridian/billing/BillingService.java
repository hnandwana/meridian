package io.superfans.meridian.billing;

import io.superfans.meridian.tenant.TenantEntity;
import io.superfans.meridian.tenant.TenantRepository;
import io.superfans.meridian.usage.dto.SummaryResponse;
import io.superfans.meridian.usage.summary.UsageSummaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

// Orchestrates the monthly billing job: processes every tenant, isolates failures, records the run.
@Slf4j
@Service
@RequiredArgsConstructor
public class BillingService {

    private final TenantRepository tenantRepository;
    private final BillingRecordRepository billingRecordRepository;
    private final BillingJobRunRepository jobRunRepository;
    private final UsageSummaryService summaryService;

    // Runs the billing job for the given month. Idempotent. Re-running skips already-billed tenants.
    public BillingJobRunEntity runForMonth(YearMonth month) {
        BillingJobRunEntity jobRun = startJobRun(month);
        log.info("Billing job started for {}, jobRunId={}", month, jobRun.getId());

        var tenants = tenantRepository.findAll();
        jobRun.setTenantsTotal(tenants.size());

        int succeeded = 0;
        int failed = 0;
        StringBuilder errors = new StringBuilder();

        for (TenantEntity tenant : tenants) {
            try {
                processTenant(tenant, month, jobRun.getId());
                succeeded++;
            } catch (Exception e) {
                failed++;
                errors.append("tenant ").append(tenant.getId())
                        .append(": ").append(e.getMessage()).append("\n");
                log.error("Billing failed for tenant {}", tenant.getId(), e);
            }
        }

        finishJobRun(jobRun, succeeded, failed, errors.toString());
        log.info("Billing job finished for {}: {} succeeded, {} failed", month, succeeded, failed);
        return jobRun;
    }

    // Fetches the monthly summary (also stores it in Redis cache) and writes the billing record.
    private void processTenant(TenantEntity tenant, YearMonth month, UUID jobRunId) {
        SummaryResponse summary = summaryService.getMonthlySummary(tenant.getId(), month);

        billingRecordRepository.insertIfAbsent(
                tenant.getId(),
                month.toString(),
                summary.plan().name(),
                summary.acceptedRequests(),
                summary.includedRequests(),
                summary.overageRequests(),
                summary.estimatedOverageCharge(),
                jobRunId
        );
    }

    // Creates the JobRun row with status RUNNING before processing starts.
    private BillingJobRunEntity startJobRun(YearMonth month) {
        BillingJobRunEntity run = new BillingJobRunEntity();
        run.setMonth(month.toString());
        run.setStartedAt(Instant.now());
        run.setStatus(BillingJobStatus.RUNNING);
        return jobRunRepository.save(run);
    }

    // Updates the JobRun row with final counts and status once all tenants are processed.
    private void finishJobRun(BillingJobRunEntity run, int succeeded, int failed, String errors) {
        run.setFinishedAt(Instant.now());
        run.setTenantsSucceeded(succeeded);
        run.setTenantsFailed(failed);
        run.setStatus(failed == 0
                ? BillingJobStatus.COMPLETED
                : BillingJobStatus.FAILED);
        run.setErrorSummary(errors.isEmpty() ? null : errors);
        jobRunRepository.save(run);
    }
}