package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Identifies a card a renter saved. Ours, never the provider's id. */
@Embeddable
public record SavedCardId(UUID value) implements Serializable {

    public SavedCardId {
        Guard.notNull(value, "SavedCardId");
    }

    public static SavedCardId newId() {
        return new SavedCardId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
