package com.carsharing.support.application.listener;

import com.carsharing.hosts.events.HostClosed;
import com.carsharing.hosts.events.HostContactDetailsChanged;
import com.carsharing.hosts.events.HostReinstated;
import com.carsharing.hosts.events.HostSuspended;
import com.carsharing.hosts.events.HostTerminated;
import com.carsharing.renters.events.RenterClosed;
import com.carsharing.renters.events.RenterContactDetailsChanged;
import com.carsharing.renters.events.RenterReinstated;
import com.carsharing.renters.events.RenterSuspended;
import com.carsharing.renters.events.RenterTerminated;
import com.carsharing.support.application.service.IRequesterAccountService;
import com.carsharing.support.domain.enums.RequesterAccountState;
import com.carsharing.support.domain.enums.RequesterKind;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Renters and Hosts suspend, terminate, reinstate and close accounts. Support keeps its copy of the account's standing
 * (what it may still ask support, who decided, until when it may appeal; support v6), notes it on the account's cases
 * still being handled, and solves the ones waiting for a requester who can no longer answer (closed accounts). Each
 * step in its own transaction; a redelivered or older event changes nothing.
 */
@Component("supportAccountEventsListener")
@RequiredArgsConstructor
public class AccountEventsListener {

    private final IRequesterAccountService accounts;

    @ApplicationModuleListener
    void on(RenterSuspended event) {
        changed(RequesterKind.RENTER, event.renterId(), RequesterAccountState.SUSPENDED, event.decidedBy(),
                event.appealUntil(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(RenterTerminated event) {
        changed(RequesterKind.RENTER, event.renterId(), RequesterAccountState.TERMINATED, event.decidedBy(),
                event.appealUntil(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(RenterReinstated event) {
        reinstated(RequesterKind.RENTER, event.renterId(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(RenterClosed event) {
        changed(RequesterKind.RENTER, event.renterId(), RequesterAccountState.CLOSED, null, null,
                event.occurredAt());
    }

    @ApplicationModuleListener
    void on(HostSuspended event) {
        changed(RequesterKind.HOST, event.hostId(), RequesterAccountState.SUSPENDED, event.decidedBy(),
                event.appealUntil(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(HostTerminated event) {
        changed(RequesterKind.HOST, event.hostId(), RequesterAccountState.TERMINATED, event.decidedBy(),
                event.appealUntil(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(HostReinstated event) {
        reinstated(RequesterKind.HOST, event.hostId(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(HostClosed event) {
        changed(RequesterKind.HOST, event.hostId(), RequesterAccountState.CLOSED, null, null, event.occurredAt());
    }

    @ApplicationModuleListener
    void on(RenterContactDetailsChanged event) {
        accounts.contactChanged(RequesterKind.RENTER, event.renterId(), event.firstName(), event.lastName(),
                event.email(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(HostContactDetailsChanged event) {
        accounts.contactChanged(RequesterKind.HOST, event.hostId(), event.firstName(), event.lastName(),
                event.email(), event.occurredAt());
    }

    private void changed(RequesterKind kind, UUID accountId, RequesterAccountState state, UUID decidedBy,
                         Instant appealUntil, Instant at) {
        accounts.standingChanged(kind, accountId, state, decidedBy, appealUntil, at);
        accounts.activeCasesOf(kind, accountId).forEach(id -> accounts.accountChanged(id, state, decidedBy));
    }

    private void reinstated(RequesterKind kind, UUID accountId, Instant at) {
        if (accounts.reinstated(kind, accountId, at)) {
            accounts.activeCasesOf(kind, accountId).forEach(accounts::accountReinstated);
        }
    }
}
