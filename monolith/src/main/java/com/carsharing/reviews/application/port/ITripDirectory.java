package com.carsharing.reviews.application.port;

import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.Trip;
import java.util.Optional;

/**
 * Reviews' own port to the trips it reviews: a trip as Booking reports it right now. Implemented by the
 * anticorruption layer {@code infrastructure.booking.BookingTripDirectory}, the only class that talks to Booking; when
 * the modules are split it becomes a REST client and nothing else changes.
 */
public interface ITripDirectory {

    /** The trip as it is now; empty when Booking knows no such booking. */
    Optional<Trip> tripOf(BookingId bookingId);
}
