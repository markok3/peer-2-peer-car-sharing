package com.carsharing.messaging.application.port;

import java.util.Optional;
import java.util.UUID;

/**
 * Messaging's own port to the owners of the accounts: the name to show for a renter or a host when their
 * conversation opens ("Ana P."). Answered from Messaging's own copy of the names, filled from Renters' and Hosts' contact
 * snapshot events (migration step 0b).
 */
public interface IParticipantDirectory {

    Optional<String> renterName(UUID renterId);

    Optional<String> hostName(UUID hostId);
}
