package com.carsharing.support.infrastructure.directory;

import com.carsharing.hosts.HostContacts;
import com.carsharing.renters.RenterContacts;
import com.carsharing.support.application.port.IRequesterDirectory;
import com.carsharing.support.domain.enums.RequesterKind;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer over Renters' and Hosts' open host services ({@link RenterContacts}, {@link HostContacts}):
 * only the account's name crosses into Support. When those modules are split, this becomes a REST client.
 */
@Component("supportRequesterDirectory")
@RequiredArgsConstructor
public class AccountModulesRequesterDirectory implements IRequesterDirectory {

    private final RenterContacts renters;
    private final HostContacts hosts;

    @Override
    public Optional<String> nameOf(RequesterKind kind, UUID accountId) {
        return switch (kind) {
            case RENTER -> renters.contactOf(accountId).map(c -> name(c.firstName(), c.lastName(), c.email()));
            case HOST -> hosts.contactOf(accountId).map(c -> name(c.firstName(), c.lastName(), c.email()));
        };
    }

    private static String name(String firstName, String lastName, String email) {
        String name = Stream.of(firstName, lastName).filter(Objects::nonNull).filter(part -> !part.isBlank())
                .map(String::strip).collect(Collectors.joining(" "));
        return name.isBlank() ? Objects.requireNonNullElse(email, "Unknown") : name;
    }
}
