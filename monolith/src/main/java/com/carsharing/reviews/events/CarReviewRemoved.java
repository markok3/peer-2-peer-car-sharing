package com.carsharing.reviews.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** Staff took the renter's review of a trip down: it no longer counts for the car or its host. */
public record CarReviewRemoved(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID hostId)
        implements DomainEvent {

    public static CarReviewRemoved of(UUID bookingId, UUID listingId, UUID hostId) {
        return new CarReviewRemoved(UUID.randomUUID(), Instant.now(), bookingId, listingId, hostId);
    }
}
