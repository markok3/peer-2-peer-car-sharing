package com.carsharing.balances.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** The provider stopped transfers to the host's payout account until the host gives more information. */
public record PayoutAccountRestricted(UUID eventId, Instant occurredAt, UUID hostId, int requirementsDue)
        implements DomainEvent {

    public static PayoutAccountRestricted of(UUID hostId, int requirementsDue) {
        return new PayoutAccountRestricted(UUID.randomUUID(), Instant.now(), hostId, requirementsDue);
    }
}
