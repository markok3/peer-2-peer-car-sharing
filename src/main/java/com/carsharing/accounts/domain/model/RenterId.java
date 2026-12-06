package com.carsharing.accounts.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.UUID;

public record RenterId(UUID value) {

    public RenterId {
        Guard.notNull(value, "RenterId");
    }

    public static RenterId newId() {
        return new RenterId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
