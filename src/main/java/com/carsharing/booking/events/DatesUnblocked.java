package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** The host freed days they had blocked. */
public record DatesUnblocked(UUID eventId, Instant occurredAt, UUID listingId, UUID blockId, LocalDate startDate,
                             LocalDate endDate) implements DomainEvent {

    public static DatesUnblocked of(UUID listingId, UUID blockId, LocalDate startDate, LocalDate endDate) {
        return new DatesUnblocked(UUID.randomUUID(), Instant.now(), listingId, blockId, startDate, endDate);
    }
}
