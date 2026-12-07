package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Identifies a reconciliation run. */
@Embeddable
public record ReconciliationRunId(UUID value) implements Serializable {

    public ReconciliationRunId {
        Guard.notNull(value, "ReconciliationRunId");
    }

    public static ReconciliationRunId newId() {
        return new ReconciliationRunId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
