package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Identifies one payout of a host's earning. */
@Embeddable
public record PayoutId(UUID value) implements Serializable {

    public PayoutId {
        Guard.notNull(value, "PayoutId");
    }

    public static PayoutId newId() {
        return new PayoutId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
