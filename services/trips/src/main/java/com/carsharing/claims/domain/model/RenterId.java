package com.carsharing.claims.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * The trip's renter (Renters' account id, the Keycloak {@code sub} in the {@code renters} realm). Damage claims' own
 * typed id, stored in a single UUID column.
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
