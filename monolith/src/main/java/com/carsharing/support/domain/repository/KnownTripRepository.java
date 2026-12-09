package com.carsharing.support.domain.repository;

import com.carsharing.support.domain.model.KnownTrip;
import com.carsharing.support.domain.model.KnownTripId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Spring Data repository of Support's copies of booked trips. */
public interface KnownTripRepository extends Repository<KnownTrip, KnownTripId> {

    KnownTrip save(KnownTrip trip);

    Optional<KnownTrip> findById(KnownTripId id);
}
