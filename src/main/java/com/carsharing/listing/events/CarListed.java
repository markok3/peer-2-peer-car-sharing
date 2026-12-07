package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.util.UUID;

/**
 * A listing became active and can be booked (first publication, relisting or resuming).
 * <p>
 * Carries the booking terms and the car summary too (added in booking plan v5), so Booking can open the car's
 * calendar without asking Listing.
 *
 * @param bookingMode        INSTANT or REQUEST
 * @param advanceNoticeHours how much notice the host needs before a trip starts
 * @param carName            make, model and year, for trip pages and emails
 * @param thumbnailUrl       the cover photo's thumbnail, {@code null} when it has none
 * @param pickupAddress      the street address, shown to the renter once booked
 */
public record CarListed(
        UUID eventId,
        Instant occurredAt,
        UUID listingId,
        UUID hostId,
        Money dailyPrice,
        String bookingMode,
        long advanceNoticeHours,
        int minTripDays,
        int maxTripDays,
        String carName,
        String thumbnailUrl,
        String city,
        String pickupAddress
) implements DomainEvent {

    public static CarListed of(UUID listingId, UUID hostId, Money dailyPrice, String bookingMode,
                               long advanceNoticeHours, int minTripDays, int maxTripDays, String carName,
                               String thumbnailUrl, String city, String pickupAddress) {
        return new CarListed(UUID.randomUUID(), Instant.now(), listingId, hostId, dailyPrice, bookingMode,
                advanceNoticeHours, minTripDays, maxTripDays, carName, thumbnailUrl, city, pickupAddress);
    }
}
