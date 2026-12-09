package com.carsharing.favourites.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies the renter whose favourites these are (Keycloak sub in the renters realm). Favourites' own typed id.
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
