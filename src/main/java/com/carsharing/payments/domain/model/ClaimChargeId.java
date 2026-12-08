package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** A claim charge's id: the id of the damage claim it pays (claims v2), so a claim is charged at most once. */
@Embeddable
public record ClaimChargeId(UUID value) implements Serializable {

    public ClaimChargeId {
        Guard.notNull(value, "ClaimChargeId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
