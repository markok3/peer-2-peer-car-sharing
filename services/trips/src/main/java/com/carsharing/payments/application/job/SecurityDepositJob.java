package com.carsharing.payments.application.job;

import com.carsharing.payments.application.service.ISecurityDepositService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Security deposit v1: looks after every deposit that isn't settled ({@code app.payments.deposit-check}, 15 minutes).
 * Renews holds that run out soon while the deposit is needed, lets go of deposits a day after the return without a
 * claim, takes an open claim's money before the hold runs out, marks holds that ran out as lapsed, and finishes calls
 * to the provider that were interrupted (holds, captures, releases, refunds). Each deposit on its own, so one failure
 * does not stop the others.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SecurityDepositJob {

    private final ISecurityDepositService deposits;

    @SchedulerLock(name = "payments.SecurityDepositJob", lockAtMostFor = "PT30M")
    @Scheduled(fixedDelayString = "${app.payments.deposit-check:PT15M}", initialDelayString = "PT1M")
    public void lookAfterDeposits() {
        deposits.depositsToLookAfter().forEach(id -> {
            try {
                deposits.lookAfter(id);
            } catch (RuntimeException e) {
                log.warn("Could not look after the security deposit of booking {}; trying again next run", id, e);
            }
        });
    }
}
