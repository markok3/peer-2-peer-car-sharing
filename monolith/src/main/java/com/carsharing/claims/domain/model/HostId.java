package com.carsharing.claims.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * The car's host (Hosts' account id, the Keycloak {@code sub} in the {@code hosts} realm). Damage claims' own typed id,
 * stored in a single UUID column.
 */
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
