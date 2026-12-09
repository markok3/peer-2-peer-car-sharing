package com.carsharing.reviews.infrastructure.booking;

import com.carsharing.booking.TripSnapshot;
import com.carsharing.booking.Trips;
import com.carsharing.reviews.application.port.ITripDirectory;
import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.HostId;
import com.carsharing.reviews.domain.model.ListingId;
import com.carsharing.reviews.domain.model.RenterId;
import com.carsharing.reviews.domain.model.Trip;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer: asks Booking's open host service {@link Trips} (a synchronous query, one hop) and translates
 * its published language into Reviews' own {@link Trip}.
 */
@Component("reviewsBookingTripDirectory")
@RequiredArgsConstructor
public class BookingTripDirectory implements ITripDirectory {

    private final Trips trips;

    @Override
    public Optional<Trip> tripOf(BookingId bookingId) {
        return trips.tripOf(bookingId.value()).map(this::toTrip);
    }

    private Trip toTrip(TripSnapshot snapshot) {
        return new Trip(new BookingId(snapshot.bookingId()), new ListingId(snapshot.listingId()),
                new RenterId(snapshot.renterId()), new HostId(snapshot.hostId()), snapshot.endDate(),
                "COMPLETED".equals(snapshot.status()), snapshot.carName());
    }
}
