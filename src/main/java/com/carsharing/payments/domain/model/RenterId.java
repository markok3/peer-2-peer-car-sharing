package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Payments' own view of a renter: the id of the renter account (the Keycloak {@code sub} of the realm
 * {@code renters}). Also the id of the renter's {@link PaymentProfile}.
 */
@Embeddable
public record RenterId(UUID value) implements Serializable {

    public RenterId {
        Guard.notNull(value, "RenterId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
