package com.carsharing.support.infrastructure.booking;

import com.carsharing.booking.TripSnapshot;
import com.carsharing.booking.Trips;
import com.carsharing.support.application.port.ITripDirectory;
import com.carsharing.support.domain.model.Trip;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer: asks Booking's open host service {@link Trips} (a synchronous query, one hop) and translates
 * its published language into Support's own {@link Trip}.
 */
@Component("supportBookingTripDirectory")
@RequiredArgsConstructor
public class BookingTripDirectory implements ITripDirectory {

    private final Trips trips;

    @Override
    public Optional<Trip> tripOf(UUID bookingId) {
        return trips.tripOf(bookingId).map(BookingTripDirectory::toTrip);
    }

    private static Trip toTrip(TripSnapshot snapshot) {
        return new Trip(snapshot.bookingId(), snapshot.renterId(), snapshot.hostId(), snapshot.carName(),
                snapshot.startDate(), snapshot.endDate(), snapshot.status());
    }
}
