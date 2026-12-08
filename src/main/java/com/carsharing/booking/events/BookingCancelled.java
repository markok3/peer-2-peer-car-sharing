package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A confirmed booking was cancelled before it started, by its renter, its host or our team ({@code cancelledBy}: the
 * renter's, the host's or the staff member's id). Carries both parties' ids so listeners can tell them without asking
 * Booking. {@code party} (RENTER, HOST, SUPPORT since support v6),
 * {@code reason}, {@code message} and {@code carName} are {@code null} on events from before host cancellation.
 * <p>
 * {@code paymentAuthorizationId}: the renter's payment hold (Payments) the booking was placed with; {@code null} on
 * bookings placed before payments plan v3, slice 2.
 */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
public record BookingCancelled(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID listingId,
        UUID renterId,
        UUID hostId,
        UUID cancelledBy,
        LocalDate startDate,
        LocalDate endDate,
        String party,
        String reason,
        String message,
        String carName,
        UUID paymentAuthorizationId
) implements DomainEvent {

    public static BookingCancelled of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, UUID cancelledBy,
                                      LocalDate startDate, LocalDate endDate, String party, String reason,
                                      String message, String carName, UUID paymentAuthorizationId) {
        return new BookingCancelled(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                cancelledBy, startDate, endDate, party, reason, message, carName, paymentAuthorizationId);
    }
}
