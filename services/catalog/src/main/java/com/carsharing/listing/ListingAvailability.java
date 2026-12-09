package com.carsharing.listing;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Port that Listing's search uses to leave out cars that are already taken for the requested dates.
 * It is part of Listing's public API and is implemented by the module that owns reservations (Booking),
 * so Listing never depends on Booking. One batched question per search (migration D2): when Listing runs in its own
 * service, the implementation is an HTTP client to Booking's {@code POST /internal/v1/car-availability}.
 */
public interface ListingAvailability {

    /**
     * @return the subset of {@code listingIds} that are NOT available between {@code startDate} (inclusive)
     *         and {@code endDate} (exclusive)
     * @throws com.carsharing.shared.domain.ServiceUnavailableException when Booking does not answer in time; the
     *         search then runs without the date filter and says so ({@code datesChecked: false}). Booking still
     *         checks the dates when the booking is placed, so nothing taken can be booked.
     */
    Set<UUID> unavailableListingIds(Collection<UUID> listingIds, LocalDate startDate, LocalDate endDate);
}
