package com.carsharing.inspections.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** The car's host marked a damage in its register as repaired. The damage is kept, no longer known damage. */
public record CarDamageRepaired(UUID eventId, Instant occurredAt, UUID damageId, UUID listingId, UUID hostId,
                                Instant repairedAt) implements DomainEvent {

    public static CarDamageRepaired of(UUID damageId, UUID listingId, UUID hostId, Instant repairedAt) {
        return new CarDamageRepaired(UUID.randomUUID(), Instant.now(), damageId, listingId, hostId, repairedAt);
    }
}
