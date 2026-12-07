package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Identifies a refund of a trip payment. Ours, never the provider's id; also the refund's idempotency key. */
@Embeddable
public record RefundId(UUID value) implements Serializable {

    public RefundId {
        Guard.notNull(value, "RefundId");
    }

    public static RefundId newId() {
        return new RefundId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
