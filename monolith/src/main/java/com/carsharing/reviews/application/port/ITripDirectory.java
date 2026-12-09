package com.carsharing.reviews.application.port;

import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.Trip;
import java.util.Optional;

/**
 * Reviews' own port to the trips it reviews: a trip as Booking last reported it. Implemented by
 * {@code infrastructure.directory.CopiedTripDirectory} over Reviews' own copy of each booked trip, filled from
 * Booking's events (migration step 6, D4; before, it asked Booking's {@code booking.Trips}).
 */
public interface ITripDirectory {

    /** The trip as it is now; empty when Booking knows no such booking. */
    Optional<Trip> tripOf(BookingId bookingId);
}
