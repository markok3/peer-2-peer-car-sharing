package com.carsharing.inspections.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies an inspection of a trip. Trip inspections' own typed id, stored in a single UUID column.
 */
@Embeddable
public record InspectionId(UUID value) implements Serializable {

    public InspectionId {
        Guard.notNull(value, "InspectionId");
    }

    public static InspectionId newId() {
        return new InspectionId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
