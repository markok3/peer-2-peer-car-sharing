package com.carsharing.balances.application.job;

import com.carsharing.balances.application.service.IPayoutService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sends released earnings to hosts' payout accounts, once a day ({@code app.balances.payout-cron}, 07:00 in
 * {@code app.balances.zone}). The provider then pays the host's bank on its own schedule. Each earning on its own,
 * so one failure does not stop the others; a failed one is tried again on the next run.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PayoutJob {

    private final IPayoutService payouts;

    @SchedulerLock(name = "balances.PayoutJob", lockAtMostFor = "PT2H")
    @Scheduled(cron = "${app.balances.payout-cron:0 0 7 * * *}", zone = "${app.balances.zone:Europe/Skopje}")
    public void payOutReleasedEarnings() {
        payouts.payable().forEach(id -> {
            try {
                payouts.payOut(id);
            } catch (RuntimeException e) {
                log.warn("Could not pay out host earning {}; trying again next run", id, e);
            }
        });
    }
}
