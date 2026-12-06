package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.UUID;

public record BookingId(UUID value) {

    public BookingId {
        Guard.notNull(value, "BookingId");
    }

    public static BookingId newId() {
        return new BookingId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
