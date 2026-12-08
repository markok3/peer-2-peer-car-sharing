package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A renter asked to book a car that the host reviews. Holds no dates. The host answers before
 * {@code responseDeadline}, or the request expires.
 * <p>
 * {@code paymentAuthorizationId}: the renter's payment hold (Payments) the booking was placed with; {@code null} on
 * bookings placed before payments plan v3, slice 2.
 */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
public record BookingRequested(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID listingId,
        UUID renterId,
        UUID hostId,
        LocalDate startDate,
        LocalDate endDate,
        Money totalPrice,
        Instant responseDeadline,
        String carName,
        String city,
        String renterFirstName,
        UUID paymentAuthorizationId
) implements DomainEvent {

    public static BookingRequested of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, LocalDate startDate,
                                      LocalDate endDate, Money totalPrice, Instant responseDeadline, String carName,
                                      String city, String renterFirstName, UUID paymentAuthorizationId) {
        return new BookingRequested(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, endDate, totalPrice, responseDeadline, carName, city, renterFirstName,
                paymentAuthorizationId);
    }
}
