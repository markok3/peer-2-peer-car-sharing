package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Our team restored a listing it had removed (support v6): it is paused (or back in progress), and the host may put it
 * on the market again.
 */
@Externalized("carsharing.listing.listings::#{listingId()}")
public record ListingRestored(UUID eventId, Instant occurredAt, UUID listingId, UUID hostId, String carName,
                              UUID restoredBy, String note) implements DomainEvent {

    public static ListingRestored of(UUID listingId, UUID hostId, String carName, UUID restoredBy, String note) {
        return new ListingRestored(UUID.randomUUID(), Instant.now(), listingId, hostId, carName, restoredBy, note);
    }
}
