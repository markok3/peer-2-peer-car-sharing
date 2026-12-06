package com.carsharing.renters;

import java.util.Optional;
import java.util.UUID;

/**
 * Open host service of Renters: how to reach a renter. Other modules ask by renter id instead of keeping a copy of
 * the renter's contact data. In-process today; when Renters becomes its own service this becomes a REST endpoint
 * and callers swap their adapter for a REST client.
 */
public interface RenterContacts {

    /** The renter's current contact details; empty when there is no such renter account. */
    Optional<RenterContact> contactOf(UUID renterId);
}
