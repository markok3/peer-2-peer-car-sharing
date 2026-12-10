package com.carsharing.hosts.infrastructure.metrics;

import com.carsharing.hosts.events.HostActivated;
import com.carsharing.hosts.events.HostClosed;
import com.carsharing.hosts.events.HostRegistered;
import com.carsharing.hosts.events.HostReinstated;
import com.carsharing.hosts.events.HostSuspended;
import com.carsharing.hosts.events.HostTerminated;
import com.carsharing.shared.infrastructure.observability.BusinessMetrics;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * Business metrics of Hosts (migration step 12 v6), counted from its own events just before their transaction
 * commits ({@code BEFORE_COMMIT}: not stored in the event publication registry, a rolled-back change is not counted).
 * {@code carsharing.accounts{role, event}}: host accounts registered, activated (ready to list), suspended,
 * terminated, reinstated, closed.
 */
@Component
@RequiredArgsConstructor
class HostsMetrics {

    static final String ACCOUNTS = "carsharing.accounts";

    private final BusinessMetrics metrics;

    @PostConstruct
    void start() {
        List.of("registered", "activated", "suspended", "terminated", "reinstated", "closed")
                .forEach(event -> metrics.start(ACCOUNTS, "role", "host", "event", event));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(HostRegistered event) {
        account("registered");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(HostActivated event) {
        account("activated");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(HostSuspended event) {
        account("suspended");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(HostTerminated event) {
        account("terminated");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(HostReinstated event) {
        account("reinstated");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(HostClosed event) {
        account("closed");
    }

    private void account(String event) {
        metrics.count(ACCOUNTS, "role", "host", "event", event);
    }
}
