package com.carsharing.payments.application.job;

import com.carsharing.payments.application.service.ITripPaymentService;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Finishes refunds still on their way after 10 minutes ({@code app.payments.pending-refunds-check}): sends those a
 * crash interrupted (same idempotency key) and re-reads the others from the provider, in case a webhook was missed.
 * Each payment on its own, so one failure does not stop the others.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PendingRefundsJob {

    static final Duration PENDING_AFTER = Duration.ofMinutes(10);

    private final ITripPaymentService tripPayments;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${app.payments.pending-refunds-check:PT10M}", initialDelayString = "PT2M")
    public void finishPendingRefunds() {
        tripPayments.withPendingRefunds(clock.instant().minus(PENDING_AFTER)).forEach(id -> {
            try {
                tripPayments.finishPendingRefunds(id);
            } catch (RuntimeException e) {
                log.warn("Could not finish the refunds of trip payment {}; trying again next run", id, e);
            }
        });
    }
}
