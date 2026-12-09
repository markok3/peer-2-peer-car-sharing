package com.carsharing.support.application.service;

import com.carsharing.support.domain.enums.KnownTripStatus;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Keeps Support's copies of booked trips ({@code KnownTrip}, migration step 7, D4) in step with Booking's events.
 * Called only by event listeners; idempotent.
 */
public interface ITripCopyService {

    /** A Booking event with the trip's facts: opens the copy when it is the first one heard. */
    void heard(UUID bookingId, UUID renterId, UUID hostId, String carName, LocalDate startDate, LocalDate endDate,
               KnownTripStatus status);

    /** {@code TripEndedEarly}. */
    void endedEarly(UUID bookingId, UUID renterId, UUID hostId, String carName, LocalDate startDate,
                    LocalDate returnDay);

    /**
     * {@code BookingCompleted}, which carries no dates. Throws while the copy is unknown, so the event is delivered
     * again after the booking's earlier events.
     */
    void completed(UUID bookingId);
}
