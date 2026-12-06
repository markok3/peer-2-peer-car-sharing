package com.carsharing.accounts.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

/**
 * Identifies a renter account. A jMolecules {@link Identifier}: stored as an embedded id in a single UUID column.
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
