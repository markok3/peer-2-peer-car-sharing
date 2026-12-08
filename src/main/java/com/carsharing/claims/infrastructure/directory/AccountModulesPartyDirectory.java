package com.carsharing.claims.infrastructure.directory;

import com.carsharing.hosts.HostContacts;
import com.carsharing.renters.RenterContacts;
import com.carsharing.claims.application.port.IPartyDirectory;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer: asks the owners of the accounts, Renters ({@link RenterContacts}) and Hosts
 * ({@link HostContacts}), for a name and turns it into what a claim shows. The only class in Damage claims that
 * knows those modules' APIs; replace it with REST clients when they are split. Last names never leave it.
 */
@Component("claimsPartyDirectory")
@RequiredArgsConstructor
public class AccountModulesPartyDirectory implements IPartyDirectory {

    private final RenterContacts renterContacts;
    private final HostContacts hostContacts;

    @Override
    public Optional<String> renterName(UUID renterId) {
        return renterContacts.contactOf(renterId).flatMap(contact -> {
            if (isBlank(contact.firstName())) {
                return Optional.empty();
            }
            String initial = isBlank(contact.lastName())
                    ? ""
                    : " " + contact.lastName().strip().substring(0, 1).toUpperCase() + ".";
            return Optional.of(contact.firstName().strip() + initial);
        });
    }

    @Override
    public Optional<String> hostName(UUID hostId) {
        return hostContacts.contactOf(hostId)
                .map(contact -> contact.firstName())
                .filter(name -> !isBlank(name))
                .map(String::strip);
    }

    private static boolean isBlank(String value) {
        return Objects.isNull(value) || value.isBlank();
    }
}
