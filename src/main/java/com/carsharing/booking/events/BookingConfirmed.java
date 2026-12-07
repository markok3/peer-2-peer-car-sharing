package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A booking is confirmed: booked instantly ({@code confirmation = "INSTANT"}) or a request the host accepted
 * ({@code "HOST_ACCEPTED"}). {@code confirmation}, {@code carName} and {@code city} are {@code null} in events
 * published before booking plan v5.
 */
public record BookingConfirmed(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID listingId,
        UUID renterId,
        UUID hostId,
        LocalDate startDate,
        LocalDate endDate,
        Money totalPrice,
        String confirmation,
        String carName,
        String city
) implements DomainEvent {

    public static BookingConfirmed of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId,
                                      LocalDate startDate, LocalDate endDate, Money totalPrice, String confirmation,
                                      String carName, String city) {
        return new BookingConfirmed(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, endDate, totalPrice, confirmation, carName, city);
    }
}
