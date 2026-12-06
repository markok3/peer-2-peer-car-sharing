package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

/**
 * Booking's reference to a renter account, by id only.
 */
public record RenterId(UUID value) implements Identifier {

    public RenterId {
        Guard.notNull(value, "RenterId");
    }

    public static RenterId newId() {
        return new RenterId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
