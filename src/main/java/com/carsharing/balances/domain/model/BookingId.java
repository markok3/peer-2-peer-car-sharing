package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Balances' copy of a booking's id (Booking). */
@Embeddable
public record BookingId(UUID value) implements Serializable {

    public BookingId {
        Guard.notNull(value, "BookingId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
