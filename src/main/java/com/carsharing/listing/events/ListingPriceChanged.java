package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

@Externalized("carsharing.listing.listings::#{listingId()}")
public record ListingPriceChanged(UUID eventId, Instant occurredAt, UUID listingId, Money dailyPrice)
        implements DomainEvent {

    public static ListingPriceChanged of(UUID listingId, Money dailyPrice) {
        return new ListingPriceChanged(UUID.randomUUID(), Instant.now(), listingId, dailyPrice);
    }
}
