package com.carsharing.listing;

import java.util.UUID;

/**
 * Port that Listing asks before a car leaves the platform (car removal v1): is a renter out on a trip with it right
 * now? Part of Listing's public API and implemented by the module that owns trips (Booking), so Listing never depends
 * on Booking. A query, one hop. In its own service the implementation is an HTTP client to Booking's
 * {@code GET /internal/v1/trips-under-way/{listingId}}.
 */
public interface TripsUnderWay {

    /**
     * @return whether the car is with a renter on a started trip that hasn't been ended
     * @throws com.carsharing.shared.domain.ServiceUnavailableException when Booking does not answer: the delisting or
     *         removal is refused (503), never decided on a guess
     */
    boolean carIsOnTrip(UUID listingId);
}
