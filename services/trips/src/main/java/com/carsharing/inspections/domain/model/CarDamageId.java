package com.carsharing.inspections.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies a damage kept in a car's damage register; chosen when the renter reports it in an inspection. Trip inspections' own typed id, stored in a single UUID column.
 */
@Embeddable
public record CarDamageId(UUID value) implements Serializable {

    public CarDamageId {
        Guard.notNull(value, "CarDamageId");
    }

    public static CarDamageId newId() {
        return new CarDamageId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
