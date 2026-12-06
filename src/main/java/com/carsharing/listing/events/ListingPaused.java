package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The host paused an active listing: it is hidden from search and takes no new bookings until it is resumed
 * (which publishes {@link CarListed} again). Existing bookings stay.
 */
public record ListingPaused(UUID eventId, Instant occurredAt, UUID listingId) implements DomainEvent {

    public static ListingPaused of(UUID listingId) {
        return new ListingPaused(UUID.randomUUID(), Instant.now(), listingId);
    }
}
