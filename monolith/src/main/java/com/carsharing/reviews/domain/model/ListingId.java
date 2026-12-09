package com.carsharing.reviews.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * A car (Listing's id), as Reviews refers to it. Reviews' own typed id, stored in a single UUID column.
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
