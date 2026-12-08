package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter changed their password in the app (the other sessions were signed out). The account gets a notice.
 */
@Externalized("carsharing.renters.renter-accounts::#{renterId()}")
public record RenterPasswordChanged(UUID eventId, Instant occurredAt, UUID renterId) implements DomainEvent {

    public static RenterPasswordChanged of(UUID renterId) {
        return new RenterPasswordChanged(UUID.randomUUID(), Instant.now(), renterId);
    }
}
