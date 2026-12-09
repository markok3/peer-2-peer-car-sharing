package com.carsharing.claims.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * The trip a claim is about (Booking's booking id). Damage claims' own typed id, stored in a single UUID column.
 */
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
