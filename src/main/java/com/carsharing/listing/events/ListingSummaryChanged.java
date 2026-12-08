package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * What trip pages and emails show about an active car changed: its name, cover photo, city or pick-up spot (address,
 * the host's pin, instructions; the pin and instructions since map location v1, {@code null} in older events).
 *
 * @param thumbnailUrl       {@code null} when the car has no processed photo
 * @param pickupInstructions {@code null} when the host gave none
 */
@Externalized("carsharing.listing.listings::#{listingId()}")
public record ListingSummaryChanged(
        UUID eventId,
        Instant occurredAt,
        UUID listingId,
        String carName,
        String thumbnailUrl,
        String city,
        String pickupAddress,
        Double pickupLatitude,
        Double pickupLongitude,
        String pickupInstructions
) implements DomainEvent {

    public static ListingSummaryChanged of(UUID listingId, String carName, String thumbnailUrl, String city,
                                           String pickupAddress, Double pickupLatitude, Double pickupLongitude,
                                           String pickupInstructions) {
        return new ListingSummaryChanged(UUID.randomUUID(), Instant.now(), listingId, carName, thumbnailUrl, city,
                pickupAddress, pickupLatitude, pickupLongitude, pickupInstructions);
    }
}
