package com.carsharing.claims.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * One entry of a claim's timeline. Damage claims' own typed id, stored in a single UUID column.
 */
@Embeddable
public record ClaimEntryId(UUID value) implements Serializable {

    public ClaimEntryId {
        Guard.notNull(value, "ClaimEntryId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
