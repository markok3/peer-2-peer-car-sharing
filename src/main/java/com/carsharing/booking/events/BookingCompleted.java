package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

public record BookingCompleted(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId)
        implements DomainEvent {

    public static BookingCompleted of(UUID bookingId, UUID listingId, UUID renterId) {
        return new BookingCompleted(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId);
    }
}
