package com.carsharing.booking.domain.repository;

import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.model.Booking;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/** Staff searches of bookings (support v6). Each filter left empty matches every booking. */
public final class BookingStaffSpecifications {

    private BookingStaffSpecifications() {
    }

    public static Specification<Booking> withId(UUID bookingId) {
        return idIs("id", bookingId);
    }

    public static Specification<Booking> ofRenter(UUID renterId) {
        return idIs("renterId", renterId);
    }

    public static Specification<Booking> ofHost(UUID hostId) {
        return idIs("hostId", hostId);
    }

    public static Specification<Booking> ofCar(UUID listingId) {
        return idIs("listingId", listingId);
    }

    public static Specification<Booking> withStatus(BookingStatus status) {
        return (root, query, cb) -> Objects.isNull(status) ? null : cb.equal(root.get("status"), status);
    }

    private static Specification<Booking> idIs(String attribute, UUID value) {
        return (root, query, cb) -> Objects.isNull(value) ? null : cb.equal(root.get(attribute).get("value"), value);
    }
}
