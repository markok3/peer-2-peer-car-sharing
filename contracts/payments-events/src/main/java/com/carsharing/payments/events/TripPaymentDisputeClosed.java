package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The bank decided a dispute of a trip payment. {@code WON}: the money stays with us. {@code LOST}: the bank gave
 * {@code amountMinor} back to the renter; Balances books it as the platform's loss (the host keeps their share).
 *
 * @param outcome {@code WON} or {@code LOST}
 */
@Externalized("carsharing.payments.trip-payments::#{tripPaymentId()}")
public record TripPaymentDisputeClosed(UUID eventId, Instant occurredAt, UUID tripPaymentId, UUID disputeId,
                                       UUID bookingId, UUID renterId, UUID hostId, String outcome, long amountMinor,
                                       String currency, String disputeReference, Instant closedAt)
        implements DomainEvent {

    public static TripPaymentDisputeClosed of(UUID tripPaymentId, UUID disputeId, UUID bookingId, UUID renterId,
                                              UUID hostId, String outcome, long amountMinor, String currency,
                                              String disputeReference, Instant closedAt) {
        return new TripPaymentDisputeClosed(UUID.randomUUID(), Instant.now(), tripPaymentId, disputeId, bookingId,
                renterId, hostId, outcome, amountMinor, currency, disputeReference, closedAt);
    }

    public boolean lost() {
        return "LOST".equals(outcome);
    }
}
