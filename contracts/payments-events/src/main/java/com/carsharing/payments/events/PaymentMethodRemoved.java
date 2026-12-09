package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** A renter removed a saved card. Payments itself reacts by forgetting it at the payment provider. */
public record PaymentMethodRemoved(UUID eventId, Instant occurredAt, UUID renterId, UUID paymentMethodId)
        implements DomainEvent {

    public static PaymentMethodRemoved of(UUID renterId, UUID paymentMethodId) {
        return new PaymentMethodRemoved(UUID.randomUUID(), Instant.now(), renterId, paymentMethodId);
    }
}
