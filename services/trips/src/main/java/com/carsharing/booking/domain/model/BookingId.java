package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies a booking. Stored as an embedded id (or reference) in a single UUID column.
 */
@Embeddable
public record BookingId(UUID value) implements Serializable {

    public BookingId {
        Guard.notNull(value, "BookingId");
    }

    public static BookingId newId() {
        return new BookingId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
