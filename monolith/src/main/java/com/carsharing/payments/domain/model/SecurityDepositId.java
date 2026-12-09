package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** A security deposit's id: the id of the booking it is for (security deposit v1), so a trip has at most one. */
@Embeddable
public record SecurityDepositId(UUID value) implements Serializable {

    public SecurityDepositId {
        Guard.notNull(value, "SecurityDepositId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
