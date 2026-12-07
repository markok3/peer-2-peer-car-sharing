package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Identifies an entry of the ledger. */
@Embeddable
public record JournalEntryId(UUID value) implements Serializable {

    public JournalEntryId {
        Guard.notNull(value, "JournalEntryId");
    }

    public static JournalEntryId newId() {
        return new JournalEntryId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
