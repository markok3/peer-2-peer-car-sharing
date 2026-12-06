package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.UUID;

public record ListingId(UUID value) {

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
