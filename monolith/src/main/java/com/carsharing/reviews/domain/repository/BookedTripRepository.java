package com.carsharing.reviews.domain.repository;

import com.carsharing.reviews.domain.model.BookedTrip;
import com.carsharing.reviews.domain.model.BookingId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Spring Data repository of Reviews' copies of booked trips. */
public interface BookedTripRepository extends Repository<BookedTrip, BookingId> {

    BookedTrip save(BookedTrip trip);

    Optional<BookedTrip> findById(BookingId id);
}
