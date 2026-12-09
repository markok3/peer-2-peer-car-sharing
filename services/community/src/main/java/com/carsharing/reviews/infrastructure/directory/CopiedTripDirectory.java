package com.carsharing.reviews.infrastructure.directory;

import com.carsharing.reviews.application.port.ITripDirectory;
import com.carsharing.reviews.domain.model.BookedTrip;
import com.carsharing.reviews.domain.model.BookingId;
import com.carsharing.reviews.domain.model.Trip;
import com.carsharing.reviews.domain.repository.BookedTripRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * {@link ITripDirectory} over Reviews' own trip copies ({@code reviews.trips}, migration step 6, D4). Replaces the
 * synchronous query to Booking's {@code booking.Trips}: the copy is filled from Booking's events.
 */
@Component("reviewsCopiedTripDirectory")
@RequiredArgsConstructor
public class CopiedTripDirectory implements ITripDirectory {

    private final BookedTripRepository trips;

    @Override
    public Optional<Trip> tripOf(BookingId bookingId) {
        return trips.findById(bookingId).flatMap(BookedTrip::asTrip);
    }
}
