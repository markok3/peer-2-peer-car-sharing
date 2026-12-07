package com.carsharing.reviews.application.port;

import java.util.Optional;
import java.util.UUID;

/**
 * Reviews' own port to the owners of the accounts: how a renter and a host are shown as authors of reviews. Implemented
 * by the anticorruption layer {@code infrastructure.directory.AccountModulesReviewerDirectory}.
 */
public interface IReviewerDirectory {

    /** "Ana P.": the renter's first name and the last name's initial. */
    Optional<String> renterName(UUID renterId);

    /** The host's first name, as the car page shows the host. */
    Optional<String> hostName(UUID hostId);
}
