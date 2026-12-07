package com.carsharing.notifications.infrastructure.directory;

import com.carsharing.hosts.HostContacts;
import com.carsharing.notifications.application.port.IRecipientDirectory;
import com.carsharing.notifications.domain.model.Recipient;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.renters.RenterContacts;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.PhoneNumber;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer: asks the owners of the accounts, Renters ({@link RenterContacts}) and Hosts
 * ({@link HostContacts}), for contact details and translates their answer into Notifications' {@link Recipient}.
 * The only class in Notifications that knows those modules' APIs; replace it with REST clients when they are split.
 */
@Component
@RequiredArgsConstructor
public class AccountModulesRecipientDirectory implements IRecipientDirectory {

    private final RenterContacts renterContacts;
    private final HostContacts hostContacts;

    @Override
    public Optional<Recipient> find(RecipientKind kind, UUID accountId) {
        return switch (kind) {
            case RENTER -> renterContacts.contactOf(accountId)
                    .map(contact -> Recipient.emailOnly(new Email(contact.email()), contact.firstName(),
                            Recipient.declinedFrom(contact.tripUpdateEmails(), contact.tipsAndOfferEmails())));
            case HOST -> hostContacts.contactOf(accountId)
                    .map(contact -> new Recipient(new Email(contact.email()), contact.firstName(),
                            Recipient.declinedFrom(contact.tripUpdateEmails(), contact.tipsAndOfferEmails()),
                            Optional.ofNullable(contact.mobileNumber()).map(PhoneNumber::new).orElse(null),
                            contact.tripUpdateTexts()));
        };
    }
}
