package com.carsharing.claims.infrastructure.metrics;

import com.carsharing.claims.events.DamageClaimAnswered;
import com.carsharing.claims.events.DamageClaimDecided;
import com.carsharing.claims.events.DamageClaimFiled;
import com.carsharing.claims.events.DamageClaimWithdrawn;
import com.carsharing.shared.infrastructure.observability.BusinessMetrics;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

import static com.carsharing.shared.infrastructure.observability.BusinessMetrics.NONE;
import static com.carsharing.shared.infrastructure.observability.BusinessMetrics.tag;

/**
 * Business metrics of Damage claims (migration step 12 v6), counted just before the claim's transaction commits (see
 * {@code BookingMetrics}): {@code carsharing.damage.claims{event, detail}} filed, answered (accepted or disputed),
 * decided (the outcome), withdrawn; {@code carsharing.damage.claims.amount{event, currency}}: claimed when filed and
 * approved when decided.
 */
@Component
@RequiredArgsConstructor
class ClaimsMetrics {

    static final String CLAIMS = "carsharing.damage.claims";
    static final String AMOUNT = "carsharing.damage.claims.amount";

    private final BusinessMetrics metrics;

    @PostConstruct
    void start() {
        List.of("filed", "withdrawn").forEach(event -> metrics.start(CLAIMS, "event", event, "detail", NONE));
        List.of("accepted", "disputed").forEach(answer -> metrics.start(CLAIMS, "event", "answered", "detail", answer));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(DamageClaimFiled event) {
        metrics.count(CLAIMS, "event", "filed", "detail", NONE);
        metrics.amount(AMOUNT, event.claimedAmount(), event.currency(), "event", "claimed");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(DamageClaimAnswered event) {
        metrics.count(CLAIMS, "event", "answered", "detail", tag(event.answer()));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(DamageClaimDecided event) {
        metrics.count(CLAIMS, "event", "decided", "detail", tag(event.outcome()));
        metrics.amount(AMOUNT, event.approvedAmount(), event.currency(), "event", "approved");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(DamageClaimWithdrawn event) {
        metrics.count(CLAIMS, "event", "withdrawn", "detail", NONE);
    }
}
