package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Support's typed id of a support case, stored in a single UUID column. */
@Embeddable
public record SupportCaseId(UUID value) implements Serializable {

    public SupportCaseId {
        Guard.notNull(value, "SupportCaseId");
    }

    public static SupportCaseId newId() {
        return new SupportCaseId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
