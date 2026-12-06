package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record BookingConfirmed(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID listingId,
        UUID renterId,
        UUID hostId,
        LocalDate startDate,
        LocalDate endDate,
        Money totalPrice
) implements DomainEvent {

    public static BookingConfirmed of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId,
                                      LocalDate startDate, LocalDate endDate, Money totalPrice) {
        return new BookingConfirmed(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, endDate, totalPrice);
    }
}
