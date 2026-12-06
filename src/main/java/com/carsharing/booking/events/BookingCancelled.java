package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A confirmed booking was cancelled before it started, by its renter or its host ({@code cancelledBy}).
 * Carries both parties' ids so listeners can tell them without asking Booking.
 */
public record BookingCancelled(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID listingId,
        UUID renterId,
        UUID hostId,
        UUID cancelledBy,
        LocalDate startDate,
        LocalDate endDate
) implements DomainEvent {

    public static BookingCancelled of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, UUID cancelledBy,
                                      LocalDate startDate, LocalDate endDate) {
        return new BookingCancelled(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                cancelledBy, startDate, endDate);
    }
}
