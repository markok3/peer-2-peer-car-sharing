package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Identifies a host's earning from one trip. */
@Embeddable
public record HostEarningId(UUID value) implements Serializable {

    public HostEarningId {
        Guard.notNull(value, "HostEarningId");
    }

    public static HostEarningId newId() {
        return new HostEarningId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
