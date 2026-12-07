package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Identifies a dispute of a trip payment. Ours, never the provider's id. */
@Embeddable
public record DisputeId(UUID value) implements Serializable {

    public DisputeId {
        Guard.notNull(value, "DisputeId");
    }

    public static DisputeId newId() {
        return new DisputeId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
