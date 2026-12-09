package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Identifies a block of days on a car's calendar ({@link CalendarBlock}). Stored as an embedded id (or reference) in a single UUID column.
 */
@Embeddable
public record BlockId(UUID value) implements Serializable {

    public BlockId {
        Guard.notNull(value, "BlockId");
    }

    public static BlockId newId() {
        return new BlockId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
