package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/** The host did not answer a request in time. */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
public record BookingRequestExpired(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID listingId,
        UUID renterId,
        UUID hostId,
        LocalDate startDate,
        LocalDate endDate,
        String carName,
        UUID paymentAuthorizationId
) implements DomainEvent {

    public static BookingRequestExpired of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId,
                                           LocalDate startDate, LocalDate endDate, String carName,
                                           UUID paymentAuthorizationId) {
        return new BookingRequestExpired(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, endDate, carName, paymentAuthorizationId);
    }
}
