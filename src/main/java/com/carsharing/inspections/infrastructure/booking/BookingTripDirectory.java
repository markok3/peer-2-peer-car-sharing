package com.carsharing.inspections.infrastructure.booking;

import com.carsharing.booking.TripSnapshot;
import com.carsharing.booking.Trips;
import com.carsharing.inspections.application.port.ITripDirectory;
import com.carsharing.inspections.domain.enums.TripStatus;
import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.HostId;
import com.carsharing.inspections.domain.model.ListingId;
import com.carsharing.inspections.domain.model.RenterId;
import com.carsharing.inspections.domain.model.Trip;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer: asks Booking's open host service {@link Trips} (a synchronous query, one hop) and translates
 * its published language into Trip inspections' own {@link Trip}.
 */
@Component
@RequiredArgsConstructor
public class BookingTripDirectory implements ITripDirectory {

    private final Trips trips;

    @Override
    public Optional<Trip> tripOf(BookingId bookingId) {
        return trips.tripOf(bookingId.value()).map(this::toTrip);
    }

    private Trip toTrip(TripSnapshot snapshot) {
        return new Trip(new BookingId(snapshot.bookingId()), new ListingId(snapshot.listingId()),
                new RenterId(snapshot.renterId()),
                new HostId(snapshot.hostId()), snapshot.startDate(), snapshot.endDate(), toStatus(snapshot.status()),
                snapshot.delivery(), snapshot.checkOutFrom());
    }

    private TripStatus toStatus(String bookingStatus) {
        return switch (bookingStatus) {
            case "CONFIRMED" -> TripStatus.UPCOMING;
            case "IN_PROGRESS" -> TripStatus.UNDER_WAY;
            case "COMPLETED" -> TripStatus.ENDED;
            default -> TripStatus.NOT_CONFIRMED;
        };
    }
}
