package com.carsharing.balances.infrastructure.hosts;

import com.carsharing.balances.application.port.IHostDirectory;
import com.carsharing.hosts.HostContact;
import com.carsharing.hosts.HostContacts;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Anticorruption adapter: Balances' {@link IHostDirectory} over Hosts' open host service. */
@Component
@RequiredArgsConstructor
public class HostContactsDirectory implements IHostDirectory {

    private final HostContacts hostContacts;

    @Override
    public Optional<String> emailOf(UUID hostId) {
        return hostContacts.contactOf(hostId).map(HostContact::email);
    }
}
