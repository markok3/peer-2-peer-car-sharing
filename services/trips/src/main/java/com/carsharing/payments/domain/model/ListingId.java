package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Payments' copy of a listed car's id (Listing, Booking). */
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
