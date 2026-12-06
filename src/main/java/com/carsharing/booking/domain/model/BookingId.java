package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

/**
 * Identifies a booking. A jMolecules {@link Identifier}: stored as an embedded id in a single UUID column.
 */
public record BookingId(UUID value) implements Identifier {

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
