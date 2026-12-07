package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * What trip pages and emails show about an active car changed: its name, cover photo, city or pick-up address.
 *
 * @param thumbnailUrl {@code null} when the car has no processed photo
 */
public record ListingSummaryChanged(
        UUID eventId,
        Instant occurredAt,
        UUID listingId,
        String carName,
        String thumbnailUrl,
        String city,
        String pickupAddress
) implements DomainEvent {

    public static ListingSummaryChanged of(UUID listingId, String carName, String thumbnailUrl, String city,
                                           String pickupAddress) {
        return new ListingSummaryChanged(UUID.randomUUID(), Instant.now(), listingId, carName, thumbnailUrl, city,
                pickupAddress);
    }
}
