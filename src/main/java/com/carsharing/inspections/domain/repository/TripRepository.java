package com.carsharing.inspections.domain.repository;

import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.Trip;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Spring Data repository of Trip inspections' local copies of booked trips. Never deleted. */
public interface TripRepository extends Repository<Trip, BookingId> {

    Trip save(Trip trip);

    Optional<Trip> findById(BookingId id);
}
