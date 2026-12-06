package com.carsharing.booking.domain.repository;

import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.RenterId;
import java.util.List;
import java.util.Optional;

/**
 * Bookings are never deleted; they are cancelled or completed.
 */
public interface BookingRepository {

    Booking save(Booking booking);

    Optional<Booking> findById(BookingId id);

    List<Booking> findByRenterId(RenterId renterId);

    List<Booking> findByHostId(HostId hostId);
}
