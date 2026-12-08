package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** A Media image. Support's own typed id, stored in a single UUID column. */
@Embeddable
public record SupportImageId(UUID value) implements Serializable {

    public SupportImageId {
        Guard.notNull(value, "SupportImageId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
