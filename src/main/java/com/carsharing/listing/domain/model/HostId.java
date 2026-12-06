package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

/**
 * Listing's reference to a host account, by id only.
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
