package com.carsharing.support.application.port;

import com.carsharing.support.domain.model.Trip;
import java.util.Optional;
import java.util.UUID;

/**
 * Support's own port to the trips cases are about: a trip as Booking last published it. Implemented by
 * {@code infrastructure.directory.CopiedTripDirectory} over Support's own copy of each booked trip, filled from
 * Booking's events (migration step 7, D4; before, it asked Booking's {@code booking.Trips}).
 */
public interface ITripDirectory {

    /** The trip as it is now; empty when Booking knows no such booking. */
    Optional<Trip> tripOf(UUID bookingId);
}
