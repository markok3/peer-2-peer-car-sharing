package com.carsharing.favourites.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * A renter saved a car to their favourites (for the first time, or again after removing it).
 */
public record CarFavourited(UUID eventId, Instant occurredAt, UUID renterId, UUID listingId) implements DomainEvent {

    public static CarFavourited of(UUID renterId, UUID listingId) {
        return new CarFavourited(UUID.randomUUID(), Instant.now(), renterId, listingId);
    }
}
