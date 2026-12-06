package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record BookingCancelled(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID listingId,
        UUID cancelledBy,
        LocalDate startDate,
        LocalDate endDate
) implements DomainEvent {

    public static BookingCancelled of(UUID bookingId, UUID listingId, UUID cancelledBy, LocalDate startDate,
                                      LocalDate endDate) {
        return new BookingCancelled(UUID.randomUUID(), Instant.now(), bookingId, listingId, cancelledBy, startDate,
                endDate);
    }
}
