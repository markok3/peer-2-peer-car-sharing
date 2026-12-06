package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

/**
 * Booking's reference to a listing (and the id of its car calendar), by id only.
 */
public record ListingId(UUID value) implements Identifier {

    public ListingId {
        Guard.notNull(value, "ListingId");
    }

    public static ListingId newId() {
        return new ListingId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
