package com.carsharing.reviews.application.service;

import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.HostId;
import com.carsharing.reviews.domain.model.ListingId;
import com.carsharing.reviews.domain.model.RenterId;
import java.time.LocalDate;

/**
 * Keeps Reviews' copies of booked trips ({@code BookedTrip}, migration step 6, D4) in step with Booking's events.
 * Called only by event listeners; idempotent, and each call opens the copy when it is the first one heard.
 */
public interface ITripCopyService {

    /** {@code BookingRequested} or {@code BookingConfirmed}. */
    void booked(TripFacts trip, LocalDate returnDay);

    /** {@code TripEndedEarly}. */
    void endedEarly(TripFacts trip, LocalDate returnDay);

    /** {@code BookingCancelled}. */
    void cancelled(TripFacts trip, LocalDate returnDay);

    /** {@code BookingCompleted}. */
    void completed(TripFacts trip);

    /** What every Booking event says about the trip. */
    record TripFacts(BookingId bookingId, ListingId listingId, RenterId renterId, HostId hostId, String carName) {
    }
}
