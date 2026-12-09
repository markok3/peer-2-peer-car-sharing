package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Support's typed id of an entry of a case's thread, stored in a single UUID column. */
@Embeddable
public record CaseEntryId(UUID value) implements Serializable {

    public CaseEntryId {
        Guard.notNull(value, "CaseEntryId");
    }

    public static CaseEntryId newId() {
        return new CaseEntryId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
