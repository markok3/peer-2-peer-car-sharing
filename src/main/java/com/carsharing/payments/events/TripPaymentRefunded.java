package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Money was paid back to the renter's card. Balances (slice 4) reduces the host's earning by it.
 *
 * @param amountMinor        this refund, in the currency's smallest unit
 * @param refundedTotalMinor everything paid back for the trip so far
 * @param chargedMinor       what the renter was charged for the trip
 * @param refundReference    the refund at the payment provider (opaque; reconciliation matches the provider's
 *                           records with it)
 */
@Externalized("carsharing.payments.trip-payments::#{tripPaymentId()}")
public record TripPaymentRefunded(UUID eventId, Instant occurredAt, UUID tripPaymentId, UUID refundId,
                                  UUID bookingId, UUID renterId, UUID hostId, long amountMinor,
                                  long refundedTotalMinor, long chargedMinor, String currency, String reason,
                                  String refundReference, Instant refundedAt) implements DomainEvent {

    public static TripPaymentRefunded of(UUID tripPaymentId, UUID refundId, UUID bookingId, UUID renterId,
                                         UUID hostId, long amountMinor, long refundedTotalMinor, long chargedMinor,
                                         String currency, String reason, String refundReference,
                                         Instant refundedAt) {
        return new TripPaymentRefunded(UUID.randomUUID(), Instant.now(), tripPaymentId, refundId, bookingId,
                renterId, hostId, amountMinor, refundedTotalMinor, chargedMinor, currency, reason, refundReference,
                refundedAt);
    }
}
