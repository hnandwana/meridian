package io.superfans.meridian.billing;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.time.ZoneOffset;

// Triggers the billing job automatically on the 1st of every month at midnight UTC.
@Slf4j
@Component
@RequiredArgsConstructor
public class BillingScheduler {

    private final BillingService billingService;

    // Cron: second=0 minute=0 hour=0 day=1, runs at 00:00:00 UTC on the 1st of each month.
    // zone="UTC" is explicit to avoid JVM timezone differences between environments.
    @Scheduled(cron = "0 0 0 1 * *", zone = "UTC")
    public void runMonthlyBilling() {
        YearMonth previousMonth = YearMonth.now(ZoneOffset.UTC).minusMonths(1);
        log.info("Scheduled billing job triggered for {}", previousMonth);
        billingService.runForMonth(previousMonth);
    }
}