package com.carsharing.support.application.listener;

import com.carsharing.hosts.events.HostClosed;
import com.carsharing.hosts.events.HostSuspended;
import com.carsharing.renters.events.RenterClosed;
import com.carsharing.renters.events.RenterSuspended;
import com.carsharing.support.application.service.IRequesterAccountService;
import com.carsharing.support.domain.enums.RequesterAccountState;
import com.carsharing.support.domain.enums.RequesterKind;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Renters and Hosts suspend and close accounts; Support notes it on the account's cases still being handled, so
 * staff know, and solves the ones waiting for a requester who can no longer answer (closed accounts). Each case in
 * its own transaction; a redelivered event changes nothing.
 */
@Component("supportAccountEventsListener")
@RequiredArgsConstructor
public class AccountEventsListener {

    private final IRequesterAccountService accounts;

    @ApplicationModuleListener
    void on(RenterSuspended event) {
        changed(RequesterKind.RENTER, event.renterId(), RequesterAccountState.SUSPENDED);
    }

    @ApplicationModuleListener
    void on(RenterClosed event) {
        changed(RequesterKind.RENTER, event.renterId(), RequesterAccountState.CLOSED);
    }

    @ApplicationModuleListener
    void on(HostSuspended event) {
        changed(RequesterKind.HOST, event.hostId(), RequesterAccountState.SUSPENDED);
    }

    @ApplicationModuleListener
    void on(HostClosed event) {
        changed(RequesterKind.HOST, event.hostId(), RequesterAccountState.CLOSED);
    }

    private void changed(RequesterKind kind, UUID accountId, RequesterAccountState state) {
        accounts.activeCasesOf(kind, accountId).forEach(id -> accounts.accountChanged(id, state));
    }
}
