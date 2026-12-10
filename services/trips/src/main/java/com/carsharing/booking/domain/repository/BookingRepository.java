package com.carsharing.booking.domain.repository;

import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.enums.EarlyReturnStatus;
import com.carsharing.booking.domain.model.ListingId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

/**
 * Bookings are never deleted; they are cancelled or completed.
 * <p>
 * Spring Data repository of the {@link Booking} aggregate. Saving publishes the booking's domain events. Staff
 * searches use {@link BookingStaffSpecifications} (support v6).
 */
public interface BookingRepository extends Repository<Booking, BookingId>, JpaSpecificationExecutor<Booking> {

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

    /** Whether a car has a booking in a status: a trip under way blocks taking the car off (car removal v1). */
    boolean existsByListingIdAndStatus(ListingId listingId, BookingStatus status);

    /** Confirmed bookings picked up on a day and not reminded yet (trip reminders). */
    List<Booking> findByStatusAndPeriodStartDateAndPickUpRemindedAtIsNull(BookingStatus status, LocalDate startDate);

    /** Trips under way that end on a day and were not reminded yet (trip reminders). */
    List<Booking> findByStatusAndPeriodEndDateAndReturnRemindedAtIsNull(BookingStatus status, LocalDate endDate);

    /** Trips under way whose agreed early return day is a given day and were not reminded yet (trip reminders). */
    List<Booking> findByStatusAndEarlyReturn_StatusAndEarlyReturn_ReturnDateAndReturnRemindedAtIsNull(
            BookingStatus status, EarlyReturnStatus earlyReturnStatus, LocalDate returnDate);

    /** Trips with an early return in one of these states whose day is before a given day (early return day job). */
    List<Booking> findByStatusAndEarlyReturn_StatusInAndEarlyReturn_ReturnDateBefore(BookingStatus status,
            Collection<EarlyReturnStatus> earlyReturnStatuses, LocalDate day);

    /** A renter's bookings in these statuses (their open requests and confirmed trips when the account ends). */
    List<Booking> findByRenterIdAndStatusIn(RenterId renterId, Collection<BookingStatus> statuses);

    /** A host's bookings in these statuses (open requests and confirmed trips when the account ends). */
    List<Booking> findByHostIdAndStatusIn(HostId hostId, Collection<BookingStatus> statuses);

    default List<Booking> findByRenterId(RenterId renterId) {
        return findByRenterIdOrderByPeriodStartDateDesc(renterId);
    }

    default List<Booking> findByHostId(HostId hostId) {
        return findByHostIdOrderByPeriodStartDateDesc(hostId);
    }
}
