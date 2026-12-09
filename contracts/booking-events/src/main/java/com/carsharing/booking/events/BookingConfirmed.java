package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A booking is confirmed: booked instantly ({@code confirmation = "INSTANT"}) or a request the host accepted
 * ({@code "HOST_ACCEPTED"}). {@code confirmation}, {@code carName} and {@code city} are {@code null} in events
 * published before booking plan v5.
 * <p>
 * {@code paymentAuthorizationId}: the renter's payment hold (Payments) the booking was placed with; {@code null} on
 * bookings placed before payments plan v3, slice 2.
 * <p>
 * {@code delivery}: {@code ADDRESS} or {@code AIRPORT} when the host brings the car (delivery v1), {@code null} when
 * the renter picks it up at its spot, and in events published before context map decisions v1.
 * <p>
 * {@code securityDeposit}: what the renter leaves on their card during the trip (security deposit v1); {@code null}
 * when the car asks for none and on bookings placed before.
 */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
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
        String city,
        UUID paymentAuthorizationId,
        Money securityDeposit,
        String delivery
) implements DomainEvent {

    public static BookingConfirmed of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, LocalDate startDate,
                                      LocalDate endDate, Money totalPrice, String confirmation, String carName,
                                      String city, UUID paymentAuthorizationId, Money securityDeposit,
                                      String delivery) {
        return new BookingConfirmed(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, endDate, totalPrice, confirmation, carName, city, paymentAuthorizationId, securityDeposit,
                delivery);
    }
}
