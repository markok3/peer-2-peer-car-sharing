package com.carsharing.hosts.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies a host account. Its value is the Keycloak user id ({@code sub}) of the host's login in the realm
 * {@code hosts}, so no id is generated here. Stored as an embedded id in a single UUID column.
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
