package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** A renter saved a card. Only the brand and last four digits, never more of the card. */
public record PaymentMethodAdded(UUID eventId, Instant occurredAt, UUID renterId, UUID paymentMethodId,
                                 String brand, String last4) implements DomainEvent {

    public static PaymentMethodAdded of(UUID renterId, UUID paymentMethodId, String brand, String last4) {
        return new PaymentMethodAdded(UUID.randomUUID(), Instant.now(), renterId, paymentMethodId, brand, last4);
    }
}
