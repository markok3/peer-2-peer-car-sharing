package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Listing's reference to a host account, by id only.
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
