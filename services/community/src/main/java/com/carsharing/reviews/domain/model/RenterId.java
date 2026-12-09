package com.carsharing.reviews.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * A renter account (Renters' id), as Reviews refers to it. Reviews' own typed id, stored in a single UUID column.
 */
@Embeddable
public record RenterId(UUID value) implements Serializable {

    public RenterId {
        Guard.notNull(value, "RenterId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
