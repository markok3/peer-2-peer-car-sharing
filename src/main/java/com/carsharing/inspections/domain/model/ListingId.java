package com.carsharing.inspections.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies the car whose condition is recorded (Listing's id). Trip inspections' own typed id, stored in a single UUID column.
 */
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
