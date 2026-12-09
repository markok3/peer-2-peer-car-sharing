package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The bank refused the hold or the charge. A failed charge of a confirmed booking ({@code bookingId} set) needs
 * staff attention.
 *
 * @param reason the provider's short reason in words for the renter (no card data)
 */
public record TripPaymentFailed(UUID eventId, Instant occurredAt, UUID tripPaymentId, UUID bookingId, UUID renterId,
                                String reason) implements DomainEvent {

    public static TripPaymentFailed of(UUID tripPaymentId, UUID bookingId, UUID renterId, String reason) {
        return new TripPaymentFailed(UUID.randomUUID(), Instant.now(), tripPaymentId, bookingId, renterId, reason);
    }
}
