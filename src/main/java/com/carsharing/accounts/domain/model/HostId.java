package com.carsharing.accounts.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies a host account. Stored as an embedded id (or reference) in a single UUID column.
 */
@Embeddable
public record HostId(UUID value) implements Serializable {

    public HostId {
        Guard.notNull(value, "HostId");
    }

    public static HostId newId() {
        return new HostId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
