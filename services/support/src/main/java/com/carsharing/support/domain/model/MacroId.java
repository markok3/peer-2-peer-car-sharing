package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Support's typed id of a macro, stored in a single UUID column. */
@Embeddable
public record MacroId(UUID value) implements Serializable {

    public MacroId {
        Guard.notNull(value, "MacroId");
    }

    public static MacroId newId() {
        return new MacroId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
