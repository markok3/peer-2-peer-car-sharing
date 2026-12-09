package com.carsharing.reviews.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * A trip (Booking's booking id); also the id of the trip's {@code TripReview}. Reviews' own typed id, stored in a single UUID column.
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
