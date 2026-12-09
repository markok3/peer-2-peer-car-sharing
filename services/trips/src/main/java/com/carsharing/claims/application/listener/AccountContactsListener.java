package com.carsharing.claims.application.listener;

import com.carsharing.claims.application.service.IPartyNameService;
import com.carsharing.claims.domain.enums.Party;
import com.carsharing.hosts.events.HostContactDetailsChanged;
import com.carsharing.renters.events.RenterContactDetailsChanged;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Keeps the names of renters and hosts from the account owners' snapshot events (migration step 0b), so names are
 * read from this module's own copy instead of asking Renters and Hosts. Asynchronous, after the owner's transaction
 * commits; retried.
 */
@Component("claimsAccountContactsListener")
@RequiredArgsConstructor
public class AccountContactsListener {

    private final IPartyNameService names;

    @ApplicationModuleListener
    void on(RenterContactDetailsChanged event) {
        names.nameChanged(Party.RENTER, event.renterId(), event.firstName(), event.lastName(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(HostContactDetailsChanged event) {
        names.nameChanged(Party.HOST, event.hostId(), event.firstName(), event.lastName(), event.occurredAt());
    }
}
