package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A listing was taken off the market. Existing bookings stay; no new ones can be made.
 */
@Externalized("carsharing.listing.listings::#{listingId()}")
public record ListingDelisted(UUID eventId, Instant occurredAt, UUID listingId) implements DomainEvent {

    public static ListingDelisted of(UUID listingId) {
        return new ListingDelisted(UUID.randomUUID(), Instant.now(), listingId);
    }
}
