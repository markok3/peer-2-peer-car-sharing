package com.carsharing.notifications.application.listener;

import com.carsharing.hosts.events.HostContactDetailsChanged;
import com.carsharing.notifications.application.service.IContactCopyService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.notifications.domain.model.RecipientContact;
import com.carsharing.renters.events.RenterContactDetailsChanged;
import com.carsharing.support.events.AgentContactDetailsChanged;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Keeps Notifications' own copies of how to reach renters, hosts and support agents from their owners' snapshot
 * events (migration step 0b). Asynchronous, after the owner's transaction commits; retried. A message whose recipient
 * has not been copied yet waits and is sent again ({@code UndeliveredNotificationsJob}).
 */
@Component("notificationsContactCopiesListener")
@RequiredArgsConstructor
public class ContactCopiesListener {

    private final IContactCopyService contacts;

    @ApplicationModuleListener
    void on(RenterContactDetailsChanged event) {
        contacts.accountContactChanged(RecipientKind.RENTER, event.renterId(), new RecipientContact.Snapshot(
                event.email(), event.firstName(), event.tripUpdateEmails(), event.tipsAndOfferEmails(), null, false,
                event.closed(), event.occurredAt()));
    }

    @ApplicationModuleListener
    void on(HostContactDetailsChanged event) {
        contacts.accountContactChanged(RecipientKind.HOST, event.hostId(), new RecipientContact.Snapshot(
                event.email(), event.firstName(), event.tripUpdateEmails(), event.tipsAndOfferEmails(),
                event.mobileNumber(), event.tripUpdateTexts(), event.closed(), event.occurredAt()));
    }

    @ApplicationModuleListener
    void on(AgentContactDetailsChanged event) {
        contacts.agentContactChanged(event.agentId(), event.name(), event.email(), event.occurredAt());
    }
}
