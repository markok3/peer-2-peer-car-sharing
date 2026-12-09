package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** The host blocked days on a car's calendar: it cannot be booked or requested then. */
public record DatesBlocked(UUID eventId, Instant occurredAt, UUID listingId, UUID blockId, LocalDate startDate,
                           LocalDate endDate) implements DomainEvent {

    public static DatesBlocked of(UUID listingId, UUID blockId, LocalDate startDate, LocalDate endDate) {
        return new DatesBlocked(UUID.randomUUID(), Instant.now(), listingId, blockId, startDate, endDate);
    }
}
