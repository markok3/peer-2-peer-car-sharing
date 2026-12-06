package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;

/**
 * A listing became active and can be booked (first publication or relisting).
 */
public record CarListed(UUID eventId, Instant occurredAt, UUID listingId, UUID hostId, Money dailyPrice)
        implements DomainEvent {

    public static CarListed of(UUID listingId, UUID hostId, Money dailyPrice) {
        return new CarListed(UUID.randomUUID(), Instant.now(), listingId, hostId, dailyPrice);
    }
}
