package com.carsharing.favourites.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Favourites' reference to a listed car (Listing's listing id), by id only. Also the id of the local {@link Car} copy.
 */
@Embeddable
public record ListingId(UUID value) implements Serializable {

    public ListingId {
        Guard.notNull(value, "ListingId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
