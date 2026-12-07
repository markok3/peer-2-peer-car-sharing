package com.carsharing.messaging.infrastructure.directory;

import com.carsharing.hosts.HostContacts;
import com.carsharing.messaging.application.port.IParticipantDirectory;
import com.carsharing.renters.RenterContacts;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer: asks the owners of the accounts, Renters ({@link RenterContacts}) and Hosts
 * ({@link HostContacts}), for a participant's name and turns it into what the chat shows ("Ana P."). The only class
 * in Messaging that knows those modules' APIs; replace it with REST clients when they are split.
 */
@Component
@RequiredArgsConstructor
public class AccountModulesParticipantDirectory implements IParticipantDirectory {

    private final RenterContacts renterContacts;
    private final HostContacts hostContacts;

    @Override
    public Optional<String> renterName(UUID renterId) {
        return renterContacts.contactOf(renterId)
                .flatMap(contact -> displayName(contact.firstName(), contact.lastName()));
    }

    @Override
    public Optional<String> hostName(UUID hostId) {
        return hostContacts.contactOf(hostId)
                .flatMap(contact -> displayName(contact.firstName(), contact.lastName()));
    }

    /** "Ana P.": the first name and the last name's initial, as peer-to-peer marketplaces show people. */
    private static Optional<String> displayName(String firstName, String lastName) {
        if (Objects.isNull(firstName) || firstName.isBlank()) {
            return Optional.empty();
        }
        String initial = Objects.isNull(lastName) || lastName.isBlank()
                ? ""
                : " " + lastName.strip().substring(0, 1).toUpperCase() + ".";
        return Optional.of(firstName.strip() + initial);
    }
}
