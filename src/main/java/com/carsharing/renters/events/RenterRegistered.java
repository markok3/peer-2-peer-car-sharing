package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A renter logged in for the first time and got a renter account.
 */
@Externalized("carsharing.renters.renter-accounts::#{renterId()}")
public record RenterRegistered(UUID eventId, Instant occurredAt, UUID renterId, String email) implements DomainEvent {

    public static RenterRegistered of(UUID renterId, String email) {
        return new RenterRegistered(UUID.randomUUID(), Instant.now(), renterId, email);
    }
}
