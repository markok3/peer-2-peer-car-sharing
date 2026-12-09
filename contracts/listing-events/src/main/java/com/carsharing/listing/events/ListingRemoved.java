package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Our team removed a listing from the platform (support v6). The host gets the statement of reasons; the listing can't
 * be relisted until staff restore it. {@code ListingDelisted} is published too when the car was on the market.
 */
@Externalized("carsharing.listing.listings::#{listingId()}")
public record ListingRemoved(UUID eventId, Instant occurredAt, UUID listingId, UUID hostId, String carName,
                             String reason, String statement, UUID removedBy) implements DomainEvent {

    public static ListingRemoved of(UUID listingId, UUID hostId, String carName, String reason, String statement,
                                    UUID removedBy) {
        return new ListingRemoved(UUID.randomUUID(), Instant.now(), listingId, hostId, carName, reason, statement,
                removedBy);
    }
}
