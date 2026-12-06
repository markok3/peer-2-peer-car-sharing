package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Booking's reference to a renter account, by id only.
 */
@Embeddable
public record RenterId(UUID value) implements Serializable {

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
