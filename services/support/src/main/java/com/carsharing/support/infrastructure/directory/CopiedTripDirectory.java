package com.carsharing.support.infrastructure.directory;

import com.carsharing.support.application.port.ITripDirectory;
import com.carsharing.support.domain.model.KnownTrip;
import com.carsharing.support.domain.model.KnownTripId;
import com.carsharing.support.domain.model.Trip;
import com.carsharing.support.domain.repository.KnownTripRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * {@link ITripDirectory} over Support's own trip copies ({@code support.trips}, migration step 7, D4). Replaces the
 * synchronous query to Booking's {@code booking.Trips}: the copy is filled from Booking's events.
 */
@Component("supportCopiedTripDirectory")
@RequiredArgsConstructor
public class CopiedTripDirectory implements ITripDirectory {

    private final KnownTripRepository trips;

    @Override
    public Optional<Trip> tripOf(UUID bookingId) {
        return trips.findById(new KnownTripId(bookingId)).map(KnownTrip::asTrip);
    }
}
