package com.carsharing.renters.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies a renter account. Its value is the Keycloak user id ({@code sub}) of the renter's login in the realm
 * {@code renters}, so no id is generated here. Stored as an embedded id in a single UUID column.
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
