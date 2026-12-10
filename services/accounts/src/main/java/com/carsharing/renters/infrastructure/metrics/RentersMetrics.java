package com.carsharing.renters.infrastructure.metrics;

import com.carsharing.renters.events.DriverLicenseVerified;
import com.carsharing.renters.events.LicenseCheckNeedsRetry;
import com.carsharing.renters.events.RenterClosed;
import com.carsharing.renters.events.RenterRegistered;
import com.carsharing.renters.events.RenterReinstated;
import com.carsharing.renters.events.RenterSuspended;
import com.carsharing.renters.events.RenterTerminated;
import com.carsharing.shared.infrastructure.observability.BusinessMetrics;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * Business metrics of Renters (migration step 12 v6), counted from its own events just before their transaction
 * commits ({@code BEFORE_COMMIT}: not stored in the event publication registry, a rolled-back change is not counted).
 * {@code carsharing.accounts{role, event}}: renter accounts registered, suspended, terminated, reinstated, closed;
 * {@code carsharing.driver.licenses{event}}: licenses verified and checks the renter has to retry.
 */
@Component
@RequiredArgsConstructor
class RentersMetrics {

    static final String ACCOUNTS = "carsharing.accounts";
    static final String LICENSES = "carsharing.driver.licenses";

    private final BusinessMetrics metrics;

    @PostConstruct
    void start() {
        List.of("registered", "suspended", "terminated", "reinstated", "closed")
                .forEach(event -> metrics.start(ACCOUNTS, "role", "renter", "event", event));
        List.of("verified", "retry_needed").forEach(event -> metrics.start(LICENSES, "event", event));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(RenterRegistered event) {
        account("registered");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(RenterSuspended event) {
        account("suspended");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(RenterTerminated event) {
        account("terminated");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(RenterReinstated event) {
        account("reinstated");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(RenterClosed event) {
        account("closed");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(DriverLicenseVerified event) {
        metrics.count(LICENSES, "event", "verified");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(LicenseCheckNeedsRetry event) {
        metrics.count(LICENSES, "event", "retry_needed");
    }

    private void account(String event) {
        metrics.count(ACCOUNTS, "role", "renter", "event", event);
    }
}
