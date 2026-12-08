package com.carsharing.claims.application.port;

import java.util.Optional;
import java.util.UUID;

/**
 * Damage claims' own port to how the host and the renter of a trip are named on a claim ("Ana P."). Implemented by
 * the anticorruption layer {@code infrastructure.directory.AccountModulesPartyDirectory}.
 */
public interface IPartyDirectory {

    Optional<String> renterName(UUID renterId);

    Optional<String> hostName(UUID hostId);
}
