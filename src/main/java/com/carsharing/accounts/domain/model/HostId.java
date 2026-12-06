package com.carsharing.accounts.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

/**
 * Identifies a host account. A jMolecules {@link Identifier}: stored as an embedded id in a single UUID column.
 */
public record HostId(UUID value) implements Identifier {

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
