package com.carsharing.payments.application.job;

import com.carsharing.payments.application.service.ITripPaymentService;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Releases holds no booking used within 30 minutes (the renter left checkout, or a crash interrupted it), every
 * 5 minutes ({@code app.payments.unlinked-holds-check}). Each in its own transactions, so one failure does not stop
 * the others; a failed one is tried again next run.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UnlinkedHoldsJob {

    static final Duration UNUSED_AFTER = Duration.ofMinutes(30);

    private final ITripPaymentService tripPayments;
    private final Clock clock;

    @SchedulerLock(name = "payments.UnlinkedHoldsJob", lockAtMostFor = "PT15M")
    @Scheduled(fixedDelayString = "${app.payments.unlinked-holds-check:PT5M}", initialDelayString = "PT1M")
    public void releaseUnusedHolds() {
        tripPayments.unlinkedSince(clock.instant().minus(UNUSED_AFTER)).forEach(id -> {
            try {
                tripPayments.releaseUnlinked(id);
            } catch (RuntimeException e) {
                log.warn("Could not release unused trip payment {}; trying again next run", id, e);
            }
        });
    }
}
