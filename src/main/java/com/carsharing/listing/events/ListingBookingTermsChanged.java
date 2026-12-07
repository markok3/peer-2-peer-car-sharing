package com.carsharing.listing.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The host changed how an active car is booked: booking mode, advance notice or trip lengths.
 *
 * @param bookingMode INSTANT or REQUEST
 */
public record ListingBookingTermsChanged(
        UUID eventId,
        Instant occurredAt,
        UUID listingId,
        String bookingMode,
        long advanceNoticeHours,
        int minTripDays,
        int maxTripDays
) implements DomainEvent {

    public static ListingBookingTermsChanged of(UUID listingId, String bookingMode, long advanceNoticeHours,
                                                int minTripDays, int maxTripDays) {
        return new ListingBookingTermsChanged(UUID.randomUUID(), Instant.now(), listingId, bookingMode,
                advanceNoticeHours, minTripDays, maxTripDays);
    }
}
