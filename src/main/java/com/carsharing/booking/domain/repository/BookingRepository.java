package com.carsharing.booking.domain.repository;

import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.model.ListingId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Bookings are never deleted; they are cancelled or completed.
 * <p>
 * Spring Data repository of the {@link Booking} aggregate. Saving publishes the booking's domain events.
 */
public interface BookingRepository extends Repository<Booking, BookingId> {

    Booking save(Booking booking);

    Optional<Booking> findById(BookingId id);

    List<Booking> findByRenterIdOrderByPeriodStartDateDesc(RenterId renterId);

    List<Booking> findByHostIdOrderByPeriodStartDateDesc(HostId hostId);

    /** All bookings of a car, for its host's calendar. */
    List<Booking> findByListingId(ListingId listingId);

    /** Requests whose host did not answer in time (index {@code bookings_request_deadline_idx}). */
    List<Booking> findByStatusAndResponseDeadlineLessThanEqual(BookingStatus status, Instant deadline);

    /** A car's bookings in a status, for finding overlapping requests (index {@code bookings_listing_status_idx}). */
    List<Booking> findByListingIdAndStatus(ListingId listingId, BookingStatus status);

    /** Confirmed bookings picked up on a day and not reminded yet (trip reminders). */
    List<Booking> findByStatusAndPeriodStartDateAndPickUpRemindedAtIsNull(BookingStatus status, LocalDate startDate);

    /** Trips under way that end on a day and were not reminded yet (trip reminders). */
    List<Booking> findByStatusAndPeriodEndDateAndReturnRemindedAtIsNull(BookingStatus status, LocalDate endDate);

    default List<Booking> findByRenterId(RenterId renterId) {
        return findByRenterIdOrderByPeriodStartDateDesc(renterId);
    }

    default List<Booking> findByHostId(HostId hostId) {
        return findByHostIdOrderByPeriodStartDateDesc(hostId);
    }
}
