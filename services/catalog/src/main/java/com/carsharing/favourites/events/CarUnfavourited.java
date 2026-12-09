package com.carsharing.favourites.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * A renter removed a car from their favourites.
 */
public record CarUnfavourited(UUID eventId, Instant occurredAt, UUID renterId, UUID listingId) implements DomainEvent {

    public static CarUnfavourited of(UUID renterId, UUID listingId) {
        return new CarUnfavourited(UUID.randomUUID(), Instant.now(), renterId, listingId);
    }
}
