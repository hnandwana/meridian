package io.superfans.meridian.billing;

import io.superfans.meridian.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BillingServiceIT extends BaseIntegrationTest {

    @Autowired
    BillingService billingService;
    @Autowired
    BillingRecordRepository billingRecordRepository;
    @Autowired
    BillingJobRunRepository jobRunRepository;

    @BeforeEach
    void wipeBillingTables() {
        billingRecordRepository.deleteAll();
        jobRunRepository.deleteAll();
    }

    @Test
    void runForMonth_createsBillingRecordPerTenant() throws Exception {
        // Given — two tenants with usage events in August 2025
        String tenantA = createTenant("BillA", "STARTER");
        String tenantB = createTenant("BillB", "GROWTH");
        postUsage(tenantA, "/x", "2025-08-01T10:00:00Z");
        postUsage(tenantB, "/y", "2025-08-01T10:00:00Z");

        // When
        var jobRun = billingService.runForMonth(YearMonth.of(2025, 8));

        // Then — job completed and billing records were created for that month
        assertThat(jobRun.getStatus()).isEqualTo(BillingJobStatus.COMPLETED);
        assertThat(jobRun.getTenantsTotal()).isGreaterThanOrEqualTo(2);
        assertThat(jobRun.getTenantsFailed()).isZero();
        assertThat(billingRecordRepository.findAll())
                .extracting(BillingRecordEntity::getMonth)
                .contains("2025-08");
    }

    @Test
    void runForMonth_isIdempotent() throws Exception {
        // Given — one tenant, job already ran once
        createTenant("Idempotent", "STARTER");
        billingService.runForMonth(YearMonth.of(2025, 8));
        long countAfterFirst = billingRecordRepository.count();

        // When — same month is run again
        billingService.runForMonth(YearMonth.of(2025, 8));

        // Then — no new billing records, but a new job run row is created
        assertThat(billingRecordRepository.count()).isEqualTo(countAfterFirst);
        assertThat(jobRunRepository.count()).isEqualTo(2);
    }

    @Test
    void manualTrigger_via_actuator_runsJob() throws Exception {
        // Given
        createTenant("ManualTrigger", "GROWTH");

        // When / Then
        mockMvc.perform(post("/actuator/billing/run").param("month", "2025-08"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.month").value("2025-08"));
    }

    @Test
    void manualTrigger_invalidMonth_returns400() throws Exception {
        mockMvc.perform(post("/actuator/billing/run").param("month", "not-a-month"))
                .andExpect(status().isBadRequest());
    }

    // --- helpers ---

    private void postUsage(String tenantId, String endpoint, String calledAt) throws Exception {
        mockMvc.perform(post("/api/v1/tenants/{id}/usage", tenantId)
                .contentType("application/json")
                .content("""
                            { "endpoint":"%s","method":"GET","responseStatus":200,
                              "responseTimeMs":10,"bytesTransferred":100,"calledAt":"%s" }
                        """.formatted(endpoint, calledAt)));
    }
}