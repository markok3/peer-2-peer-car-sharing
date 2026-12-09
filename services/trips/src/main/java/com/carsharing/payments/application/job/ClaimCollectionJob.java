package com.carsharing.payments.application.job;

import com.carsharing.payments.application.service.IClaimChargeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Claims v3: collects unpaid damage claims ({@code app.payments.claim-collection-check}, 15 minutes). For each claim
 * still to be paid it takes the steps of the {@code ClaimCollectionPolicy} that are due: the reminder, overdue (new
 * trips refused), the automatic charge of the trip's card and its retries, the escalation to staff and, last, the
 * platform paying the host. Each claim on its own, so one failure does not stop the others.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClaimCollectionJob {

    private final IClaimChargeService claimCharges;

    @SchedulerLock(name = "payments.ClaimCollectionJob", lockAtMostFor = "PT30M")
    @Scheduled(fixedDelayString = "${app.payments.claim-collection-check:PT15M}", initialDelayString = "PT1M")
    public void collect() {
        claimCharges.unpaidClaimIds().forEach(id -> {
            try {
                claimCharges.collect(id);
            } catch (RuntimeException e) {
                log.warn("Could not collect damage claim {}; trying again next run", id, e);
            }
        });
    }
}
