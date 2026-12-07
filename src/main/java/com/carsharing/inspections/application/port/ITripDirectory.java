package com.carsharing.inspections.application.port;

import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.Trip;
import java.util.Optional;

/**
 * Trip inspections' own port to the trips it inspects: a trip as Booking reports it right now. Implemented by the
 * anticorruption layer {@code infrastructure.booking.BookingTripDirectory}, the only class that talks to Booking; when
 * the modules are split it becomes a REST client and nothing else changes.
 */
public interface ITripDirectory {

    /** The trip as it is now; empty when Booking knows no such booking. */
    Optional<Trip> tripOf(BookingId bookingId);
}
