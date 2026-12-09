package com.carsharing.support.application.port;

import com.carsharing.support.domain.model.Trip;
import java.util.Optional;
import java.util.UUID;

/**
 * Support's own port to the trips cases are about: a trip as Booking reports it right now. Implemented by the
 * anticorruption layer {@code infrastructure.booking.BookingTripDirectory}, the only class that talks to Booking; when
 * the modules are split it becomes a REST client and nothing else changes.
 */
public interface ITripDirectory {

    /** The trip as it is now; empty when Booking knows no such booking. */
    Optional<Trip> tripOf(UUID bookingId);
}
