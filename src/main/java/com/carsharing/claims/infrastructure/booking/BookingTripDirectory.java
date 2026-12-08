package com.carsharing.claims.infrastructure.booking;

import com.carsharing.booking.TripSnapshot;
import com.carsharing.booking.Trips;
import com.carsharing.claims.application.port.ITripDirectory;
import com.carsharing.claims.domain.model.BookingId;
import com.carsharing.claims.domain.model.HostId;
import com.carsharing.claims.domain.model.ListingId;
import com.carsharing.claims.domain.model.RenterId;
import com.carsharing.claims.domain.model.Trip;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer: asks Booking's open host service {@link Trips} (a synchronous query, one hop) and translates
 * its published language into Damage claims' own {@link Trip}.
 */
@Component("claimsBookingTripDirectory")
@RequiredArgsConstructor
public class BookingTripDirectory implements ITripDirectory {

    private final Trips trips;

    @Override
    public Optional<Trip> tripOf(BookingId bookingId) {
        return trips.tripOf(bookingId.value()).map(this::toTrip);
    }

    private Trip toTrip(TripSnapshot snapshot) {
        return new Trip(new BookingId(snapshot.bookingId()), new ListingId(snapshot.listingId()),
                new RenterId(snapshot.renterId()), new HostId(snapshot.hostId()), snapshot.startDate(),
                snapshot.endDate(), "COMPLETED".equals(snapshot.status()), snapshot.carName());
    }
}
