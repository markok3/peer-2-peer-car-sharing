package com.carsharing.inspections.application.service;

import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.HostId;
import com.carsharing.inspections.domain.model.ListingId;
import com.carsharing.inspections.domain.model.RenterId;
import java.time.LocalDate;

/**
 * Keeps Trip inspections' local copy of booked trips ({@code Trip}) in step with Booking's events (context map
 * decisions v1). Used only by {@code BookingTripsListener}; every method is idempotent, because an event can be
 * delivered more than once and out of order.
 */
public interface ITripCopyService {

    /** The facts every Booking event about a trip carries; the copy is opened by whichever event arrives first. */
    record TripFacts(BookingId bookingId, ListingId listingId, RenterId renterId, HostId hostId, LocalDate startDate,
                     LocalDate endDate) {
    }

    void confirmed(TripFacts trip, String deliveryKind);

    void started(TripFacts trip);

    void returnsEarly(TripFacts trip, LocalDate returnDate);

    void earlyReturnMissed(TripFacts trip);

    void cancelled(TripFacts trip);

    /** {@code BookingCompleted} carries no dates, so it only closes a copy that is already there. */
    void ended(BookingId bookingId);
}
