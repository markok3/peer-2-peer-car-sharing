package com.carsharing.balances.infrastructure.metrics;

import com.carsharing.balances.events.HostEarningRecorded;
import com.carsharing.balances.events.PayoutFailed;
import com.carsharing.balances.events.PayoutSent;
import com.carsharing.shared.infrastructure.observability.BusinessMetrics;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Business metrics of Balances (migration step 12 v6), counted just before the transaction commits (see
 * {@code BookingMetrics}): {@code carsharing.payouts{event}} sent and failed (after the last attempt) and
 * {@code carsharing.payouts.amount{currency}} sent to hosts; {@code carsharing.host.earnings{event}} recorded.
 */
@Component
@RequiredArgsConstructor
class BalancesMetrics {

    static final String PAYOUTS = "carsharing.payouts";
    static final String PAYOUTS_AMOUNT = "carsharing.payouts.amount";
    static final String EARNINGS = "carsharing.host.earnings";

    private final BusinessMetrics metrics;

    @PostConstruct
    void start() {
        metrics.start(PAYOUTS, "event", "sent");
        metrics.start(PAYOUTS, "event", "failed");
        metrics.start(EARNINGS, "event", "recorded");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(PayoutSent event) {
        metrics.count(PAYOUTS, "event", "sent");
        metrics.amountMinor(PAYOUTS_AMOUNT, event.amountMinor(), event.currency());
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(PayoutFailed event) {
        metrics.count(PAYOUTS, "event", "failed");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(HostEarningRecorded event) {
        metrics.count(EARNINGS, "event", "recorded");
    }
}
