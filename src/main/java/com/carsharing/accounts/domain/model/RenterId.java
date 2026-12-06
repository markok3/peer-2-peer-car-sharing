package com.carsharing.accounts.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies a renter account. Stored as an embedded id (or reference) in a single UUID column.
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
