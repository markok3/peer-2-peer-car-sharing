package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter closed their own account: it can no longer book.
 */
@Externalized("carsharing.renters.renter-accounts::#{renterId()}")
public record RenterClosed(UUID eventId, Instant occurredAt, UUID renterId) implements DomainEvent {

    public static RenterClosed of(UUID renterId) {
        return new RenterClosed(UUID.randomUUID(), Instant.now(), renterId);
    }
}
