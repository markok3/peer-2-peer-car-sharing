package com.carsharing.listing;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Port that Listing's search uses to leave out cars that are already taken for the requested dates.
 * It is part of Listing's public API and is implemented by the module that owns reservations (Booking),
 * so Listing never depends on Booking.
 */
public interface ListingAvailability {

    /**
     * @return the subset of {@code listingIds} that are NOT available between {@code startDate} (inclusive)
     *         and {@code endDate} (exclusive)
     */
    Set<UUID> unavailableListingIds(Collection<UUID> listingIds, LocalDate startDate, LocalDate endDate);
}
