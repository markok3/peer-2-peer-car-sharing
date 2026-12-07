package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Identifies a renter's payment for one trip (one hold on their card). Ours, never the provider's id. Booking calls it the payment authorization id. */
@Embeddable
public record TripPaymentId(UUID value) implements Serializable {

    public TripPaymentId {
        Guard.notNull(value, "TripPaymentId");
    }

    public static TripPaymentId newId() {
        return new TripPaymentId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
