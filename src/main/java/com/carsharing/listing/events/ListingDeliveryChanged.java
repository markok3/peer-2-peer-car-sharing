package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The host of an active listing changed how they deliver the car (delivery v1).
 *
 * @param delivery {@code null} when the host no longer delivers at all
 */
@Externalized("carsharing.listing.listings::#{listingId()}")
public record ListingDeliveryChanged(UUID eventId, Instant occurredAt, UUID listingId, DeliveryOptions delivery)
        implements DomainEvent {

    public static ListingDeliveryChanged of(UUID listingId, DeliveryOptions delivery) {
        return new ListingDeliveryChanged(UUID.randomUUID(), Instant.now(), listingId, delivery);
    }
}
