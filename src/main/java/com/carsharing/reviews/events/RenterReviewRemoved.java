package com.carsharing.reviews.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** Staff took the host's review of a renter down: it no longer counts for the renter. */
public record RenterReviewRemoved(UUID eventId, Instant occurredAt, UUID bookingId, UUID renterId)
        implements DomainEvent {

    public static RenterReviewRemoved of(UUID bookingId, UUID renterId) {
        return new RenterReviewRemoved(UUID.randomUUID(), Instant.now(), bookingId, renterId);
    }
}
