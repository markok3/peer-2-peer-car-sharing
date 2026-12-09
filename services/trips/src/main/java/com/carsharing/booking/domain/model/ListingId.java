package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Booking's reference to a listing (and the id of its car calendar), by id only.
 */
@Embeddable
public record ListingId(UUID value) implements Serializable {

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
