package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The bank refused to pay money back to the renter's card (for example a closed card account). Needs staff
 * attention: the renter is still owed {@code amountMinor}.
 */
@Externalized("carsharing.payments.trip-payments::#{tripPaymentId()}")
public record TripPaymentRefundFailed(UUID eventId, Instant occurredAt, UUID tripPaymentId, UUID refundId,
                                      UUID bookingId, UUID renterId, long amountMinor, String currency,
                                      String reason) implements DomainEvent {

    public static TripPaymentRefundFailed of(UUID tripPaymentId, UUID refundId, UUID bookingId, UUID renterId,
                                             long amountMinor, String currency, String reason) {
        return new TripPaymentRefundFailed(UUID.randomUUID(), Instant.now(), tripPaymentId, refundId, bookingId,
                renterId, amountMinor, currency, reason);
    }
}
