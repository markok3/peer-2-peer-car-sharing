package com.carsharing.booking;

import java.util.UUID;

/**
 * Port that Booking asks before a trip with a security deposit starts (security deposit v1): has the renter left the
 * deposit on their card? Part of Booking's public API and implemented by the module that holds the money (Payments),
 * so Booking never depends on it. Answered from the implementer's own data (one hop, no chain); a query only, it never
 * changes state. After a split this becomes a REST call to the Payments service.
 */
public interface TripDeposits {

    /** Whether this booking's security deposit is held on the renter's card (or secured otherwise) right now. */
    boolean isSecured(UUID bookingId);
}
