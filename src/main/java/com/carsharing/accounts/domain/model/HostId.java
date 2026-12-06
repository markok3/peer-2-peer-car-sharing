package com.carsharing.accounts.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.UUID;

public record HostId(UUID value) {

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
