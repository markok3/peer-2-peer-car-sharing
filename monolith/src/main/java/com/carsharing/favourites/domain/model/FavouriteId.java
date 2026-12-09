package com.carsharing.favourites.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies a renter's favourite (one per renter and car). Favourites' own typed id, stored in a single UUID column.
 */
@Embeddable
public record FavouriteId(UUID value) implements Serializable {

    public FavouriteId {
        Guard.notNull(value, "FavouriteId");
    }

    public static FavouriteId newId() {
        return new FavouriteId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
