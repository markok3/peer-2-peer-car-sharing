package com.carsharing.booking;

import java.util.Optional;
import java.util.UUID;

/**
 * Open host service of Booking: the current state of a trip, for modules that act on a trip (Trip inspections asks
 * it when the renter opens a check-in or check-out). Read-only, answered from Booking's own data. In-process today;
 * when Booking becomes its own service this becomes a REST endpoint and callers swap their adapter for a REST client.
 */
public interface Trips {

    /** The booking's trip as it is now; empty when there is no such booking. */
    Optional<TripSnapshot> tripOf(UUID bookingId);
}
