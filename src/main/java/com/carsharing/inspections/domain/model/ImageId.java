package com.carsharing.inspections.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies a Media image used as an inspection photo. Trip inspections' own typed id, stored in a single UUID column.
 */
@Embeddable
public record ImageId(UUID value) implements Serializable {

    public ImageId {
        Guard.notNull(value, "ImageId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
