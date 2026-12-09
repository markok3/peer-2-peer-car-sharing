package com.carsharing.reviews.application.service.impl;

import com.carsharing.reviews.application.service.ITripCopyService;
import com.carsharing.reviews.domain.model.BookedTrip;
import com.carsharing.reviews.domain.repository.BookedTripRepository;
import java.time.LocalDate;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps Reviews' trip copies (see {@link ITripCopyService}). */
@Service
@Transactional
@RequiredArgsConstructor
public class TripCopyServiceImpl implements ITripCopyService {

    private final BookedTripRepository trips;

    @Override
    public void booked(TripFacts trip, LocalDate returnDay) {
        change(trip, copy -> copy.booked(returnDay));
    }

    @Override
    public void endedEarly(TripFacts trip, LocalDate returnDay) {
        change(trip, copy -> copy.endedEarlyOn(returnDay));
    }

    @Override
    public void cancelled(TripFacts trip, LocalDate returnDay) {
        change(trip, copy -> {
            copy.booked(returnDay);
            copy.cancelled();
        });
    }

    @Override
    public void completed(TripFacts trip) {
        change(trip, BookedTrip::completed);
    }

    private void change(TripFacts facts, Consumer<BookedTrip> change) {
        BookedTrip copy = trips.findById(facts.bookingId())
                .orElseGet(() -> BookedTrip.heardOf(facts.bookingId(), facts.listingId(), facts.renterId(),
                        facts.hostId(), facts.carName()));
        change.accept(copy);
        trips.save(copy);
    }
}
