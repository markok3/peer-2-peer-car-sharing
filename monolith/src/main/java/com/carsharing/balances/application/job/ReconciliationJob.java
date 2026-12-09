package com.carsharing.balances.application.job;

import com.carsharing.balances.application.service.IReconciliationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Reconciles the hosts' balances, the ledger and the payment provider's records once a day
 * ({@code app.balances.reconciliation-cron}, 03:30 in {@code app.balances.zone}), before the payouts at 07:00.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReconciliationJob {

    private final IReconciliationService reconciliation;

    @SchedulerLock(name = "balances.ReconciliationJob", lockAtMostFor = "PT2H")
    @Scheduled(cron = "${app.balances.reconciliation-cron:0 30 3 * * *}", zone = "${app.balances.zone:Europe/Skopje}")
    public void reconcile() {
        try {
            reconciliation.reconcile();
        } catch (RuntimeException e) {
            log.error("Reconciliation failed; trying again next run", e);
        }
    }
}
