package com.carsharing.support.application.service.impl;

import com.carsharing.support.application.service.ITripCopyService;
import com.carsharing.support.domain.enums.KnownTripStatus;
import com.carsharing.support.domain.model.KnownTrip;
import com.carsharing.support.domain.model.KnownTripId;
import com.carsharing.support.domain.repository.KnownTripRepository;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps Support's trip copies (see {@link ITripCopyService}). */
@Service("supportTripCopyService")
@Transactional
@RequiredArgsConstructor
public class TripCopyServiceImpl implements ITripCopyService {

    private final KnownTripRepository trips;

    @Override
    public void heard(UUID bookingId, UUID renterId, UUID hostId, String carName, LocalDate startDate,
                      LocalDate endDate, KnownTripStatus status) {
        KnownTripId id = new KnownTripId(bookingId);
        KnownTrip copy = trips.findById(id)
                .map(known -> {
                    known.heard(status, startDate, endDate);
                    return known;
                })
                .orElseGet(() -> KnownTrip.heardOf(id, renterId, hostId, carName, startDate, endDate, status));
        trips.save(copy);
    }

    @Override
    public void endedEarly(UUID bookingId, UUID renterId, UUID hostId, String carName, LocalDate startDate,
                           LocalDate returnDay) {
        KnownTripId id = new KnownTripId(bookingId);
        KnownTrip copy = trips.findById(id)
                .orElseGet(() -> KnownTrip.heardOf(id, renterId, hostId, carName, startDate, returnDay,
                        KnownTripStatus.IN_PROGRESS));
        copy.endedEarlyOn(returnDay);
        trips.save(copy);
    }

    @Override
    public void completed(UUID bookingId) {
        KnownTrip copy = trips.findById(new KnownTripId(bookingId))
                .orElseThrow(() -> new IllegalStateException(
                        "Support has not heard of booking %s yet; its completion waits".formatted(bookingId)));
        copy.completed();
        trips.save(copy);
    }
}
