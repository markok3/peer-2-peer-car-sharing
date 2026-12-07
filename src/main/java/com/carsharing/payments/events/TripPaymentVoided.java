package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The hold on the renter's card was released without charging.
 *
 * @param bookingId the booking it was for, or {@code null} if no booking used it
 * @param reason    {@code BOOKING_DECLINED}, {@code BOOKING_EXPIRED}, {@code BOOKING_CANCELLED}, {@code NOT_USED} or
 *                  {@code RELEASED_BY_PROVIDER}
 */
public record TripPaymentVoided(UUID eventId, Instant occurredAt, UUID tripPaymentId, UUID bookingId, UUID renterId,
                                String reason) implements DomainEvent {

    public static TripPaymentVoided of(UUID tripPaymentId, UUID bookingId, UUID renterId, String reason) {
        return new TripPaymentVoided(UUID.randomUUID(), Instant.now(), tripPaymentId, bookingId, renterId, reason);
    }
}
