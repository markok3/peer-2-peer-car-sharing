package com.carsharing.inspections.domain.repository;

import com.carsharing.inspections.domain.enums.InspectionStage;
import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.InspectionId;
import com.carsharing.inspections.domain.model.RenterId;
import com.carsharing.inspections.domain.model.TripInspection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Inspections are never deleted; once completed they never change.
 * <p>
 * Spring Data repository of the {@link TripInspection} aggregate. Saving publishes its domain events.
 */
public interface TripInspectionRepository extends Repository<TripInspection, InspectionId> {

    TripInspection save(TripInspection inspection);

    Optional<TripInspection> findById(InspectionId id);

    /** At most one per trip and stage (constraint {@code trip_inspections_one_per_stage}). */
    Optional<TripInspection> findByBookingIdAndStage(BookingId bookingId, InspectionStage stage);

    /** A trip's check-in and check-out, check-in first. */
    List<TripInspection> findByBookingIdOrderByStartedAtAsc(BookingId bookingId);

    /** A renter's inspections, to fill in photos when Media processes one of their images. */
    List<TripInspection> findByRenterId(RenterId renterId);

    default List<TripInspection> findByBookingId(BookingId bookingId) {
        return findByBookingIdOrderByStartedAtAsc(bookingId);
    }
}
