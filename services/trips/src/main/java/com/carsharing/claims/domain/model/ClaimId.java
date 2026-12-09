package com.carsharing.claims.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * A damage claim. Damage claims' own typed id, stored in a single UUID column.
 */
@Embeddable
public record ClaimId(UUID value) implements Serializable {

    public ClaimId {
        Guard.notNull(value, "ClaimId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
