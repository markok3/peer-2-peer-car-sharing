package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Balances' copy of a host account's id (the Keycloak sub of the realm hosts). */
@Embeddable
public record HostId(UUID value) implements Serializable {

    public HostId {
        Guard.notNull(value, "HostId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
