package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A request was declined: by the host ({@code reason = "DECLINED_BY_HOST"}, with an optional {@code message} for the
 * renter) or because the host accepted another request for some of the same days or blocked them
 * ({@code "DATES_TAKEN"}).
 */
public record BookingDeclined(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID listingId,
        UUID renterId,
        UUID hostId,
        LocalDate startDate,
        LocalDate endDate,
        String reason,
        String message,
        String carName
) implements DomainEvent {

    public static BookingDeclined of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, LocalDate startDate,
                                     LocalDate endDate, String reason, String message, String carName) {
        return new BookingDeclined(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, endDate, reason, message, carName);
    }
}
