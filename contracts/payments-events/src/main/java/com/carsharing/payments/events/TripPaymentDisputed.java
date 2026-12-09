package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter disputed a charged trip payment with their bank: the bank holds {@code amountMinor} back until it
 * decides. Balances stops the host's payouts until then.
 *
 * @param disputeReference the dispute at the payment provider (opaque; reconciliation matches the provider's records
 *                         with it)
 * @param reason           the bank's reason code, for staff
 */
@Externalized("carsharing.payments.trip-payments::#{tripPaymentId()}")
public record TripPaymentDisputed(UUID eventId, Instant occurredAt, UUID tripPaymentId, UUID disputeId,
                                  UUID bookingId, UUID renterId, UUID hostId, long amountMinor, String currency,
                                  String reason, String disputeReference, Instant openedAt) implements DomainEvent {

    public static TripPaymentDisputed of(UUID tripPaymentId, UUID disputeId, UUID bookingId, UUID renterId,
                                         UUID hostId, long amountMinor, String currency, String reason,
                                         String disputeReference, Instant openedAt) {
        return new TripPaymentDisputed(UUID.randomUUID(), Instant.now(), tripPaymentId, disputeId, bookingId,
                renterId, hostId, amountMinor, currency, reason, disputeReference, openedAt);
    }
}
