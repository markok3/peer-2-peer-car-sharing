package com.carsharing.inspections.application.service.impl;

import com.carsharing.inspections.application.service.ITripCopyService;
import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.Trip;
import com.carsharing.inspections.domain.repository.TripRepository;
import java.time.LocalDate;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Copies Booking's facts into Trip inspections' {@link Trip}: load (or open) the copy, apply the event, save. Decides
 * no rule; the copy itself keeps its status moving only forward.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class TripCopyServiceImpl implements ITripCopyService {

    private final TripRepository trips;

    @Override
    public void confirmed(TripFacts trip, String deliveryKind) {
        apply(trip, copy -> copy.confirmed(deliveryKind));
    }

    @Override
    public void started(TripFacts trip) {
        apply(trip, Trip::started);
    }

    @Override
    public void returnsEarly(TripFacts trip, LocalDate returnDate) {
        apply(trip, copy -> copy.returnsEarlyOn(returnDate));
    }

    @Override
    public void earlyReturnMissed(TripFacts trip) {
        apply(trip, Trip::earlyReturnMissed);
    }

    @Override
    public void cancelled(TripFacts trip) {
        apply(trip, Trip::cancelled);
    }

    @Override
    public void ended(BookingId bookingId) {
        trips.findById(bookingId).ifPresent(trip -> {
            trip.ended();
            trips.save(trip);
        });
    }

    private void apply(TripFacts facts, Consumer<Trip> change) {
        Trip trip = trips.findById(facts.bookingId())
                .orElseGet(() -> Trip.heardOf(facts.bookingId(), facts.listingId(), facts.renterId(),
                        facts.hostId(), facts.startDate(), facts.endDate()));
        change.accept(trip);
        trips.save(trip);
    }
}
