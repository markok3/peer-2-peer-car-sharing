package com.carsharing.booking;

import java.util.Optional;
import java.util.UUID;

/**
 * Port that Booking asks before a trip starts or ends: has the renter finished the inspection of the car? Part of
 * Booking's public API and implemented by the module that owns inspections (Trip inspections), so Booking never
 * depends on it. Answered from the implementer's own data (one hop, no chain); a query only, it never changes state.
 */
public interface TripInspections {

    /** Whether the renter completed the check-in inspection (at pick-up) of this booking's trip. */
    boolean isCheckInCompleted(UUID bookingId);

    /** Whether the renter completed the check-out inspection (at return) of this booking's trip. */
    boolean isCheckOutCompleted(UUID bookingId);

    /**
     * Extra mileage v1: the odometer at the trip's completed check-in and check-out, in kilometres; empty when either
     * inspection is missing or has no reading.
     */
    Optional<TripOdometer> odometerOf(UUID bookingId);
}
