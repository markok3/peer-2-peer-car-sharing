package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

/**
 * Identifies a listing. A jMolecules {@link Identifier}: stored as an embedded id in a single UUID column.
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
