package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** A booking, as Support's copy of a trip knows it ({@link KnownTrip}); the same id as Booking's. */
@Embeddable
public record KnownTripId(UUID value) implements Serializable {

    public KnownTripId {
        Guard.notNull(value, "KnownTripId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
