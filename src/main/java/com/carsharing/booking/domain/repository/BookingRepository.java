package com.carsharing.booking.domain.repository;

import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.RenterId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Bookings are never deleted; they are cancelled or completed.
 * <p>
 * Spring Data repository of the {@link Booking} aggregate. Saving publishes the booking's domain events.
 */
@org.jmolecules.ddd.annotation.Repository
public interface BookingRepository extends Repository<Booking, BookingId> {

    Booking save(Booking booking);

    Optional<Booking> findById(BookingId id);

    List<Booking> findByRenterIdOrderByPeriodStartDateDesc(RenterId renterId);

    List<Booking> findByHostIdOrderByPeriodStartDateDesc(HostId hostId);

    default List<Booking> findByRenterId(RenterId renterId) {
        return findByRenterIdOrderByPeriodStartDateDesc(renterId);
    }

    default List<Booking> findByHostId(HostId hostId) {
        return findByHostIdOrderByPeriodStartDateDesc(hostId);
    }
}
