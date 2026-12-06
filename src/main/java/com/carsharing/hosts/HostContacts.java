package com.carsharing.hosts;

import java.util.Optional;
import java.util.UUID;

/**
 * Open host service of Hosts: how to reach a host. Other modules ask by host id instead of keeping a copy of
 * the host's contact data. In-process today; when Hosts becomes its own service this becomes a REST endpoint
 * and callers swap their adapter for a REST client.
 */
public interface HostContacts {

    /** The host's current contact details; empty when there is no such host account. */
    Optional<HostContact> contactOf(UUID hostId);
}
