package com.carsharing.messaging.application.listener;

import com.carsharing.messaging.application.service.IParticipantNameService;
import com.carsharing.messaging.domain.enums.ParticipantRole;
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
@Component("messagingAccountContactsListener")
@RequiredArgsConstructor
public class AccountContactsListener {

    private final IParticipantNameService names;

    @ApplicationModuleListener
    void on(RenterContactDetailsChanged event) {
        names.nameChanged(ParticipantRole.RENTER, event.renterId(), event.firstName(), event.lastName(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(HostContactDetailsChanged event) {
        names.nameChanged(ParticipantRole.HOST, event.hostId(), event.firstName(), event.lastName(), event.occurredAt());
    }
}
