package com.carsharing.messaging.application.port;

import java.util.Optional;
import java.util.UUID;

/**
 * Messaging's own port to the owners of the accounts: the name to show for a renter or a host when their
 * conversation opens ("Ana P."). Implemented by an anticorruption layer over {@code renters.RenterContacts} and
 * {@code hosts.HostContacts}; after a split, a REST client.
 */
public interface IParticipantDirectory {

    Optional<String> renterName(UUID renterId);

    Optional<String> hostName(UUID hostId);
}
