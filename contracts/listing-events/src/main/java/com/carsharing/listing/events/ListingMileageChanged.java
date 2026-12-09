package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The host of an active listing changed how far renters may drive (extra mileage v1). Only new bookings take it;
 * booked trips keep the mileage they were booked with.
 *
 * @param dailyMileageLimit kilometres included per trip day, {@code null} for unlimited
 * @param extraKmFee        the fee per kilometre over the trip's allowance, {@code null} for unlimited
 */
@Externalized("carsharing.listing.listings::#{listingId()}")
public record ListingMileageChanged(UUID eventId, Instant occurredAt, UUID listingId, Integer dailyMileageLimit,
                                    Money extraKmFee) implements DomainEvent {

    public static ListingMileageChanged of(UUID listingId, Integer dailyMileageLimit, Money extraKmFee) {
        return new ListingMileageChanged(UUID.randomUUID(), Instant.now(), listingId, dailyMileageLimit, extraKmFee);
    }
}
