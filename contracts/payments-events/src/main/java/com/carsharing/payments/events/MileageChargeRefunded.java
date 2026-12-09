package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Part or all of a mileage charge went back to the renter's card after our team decided their dispute (extra mileage
 * v1). Balances takes it back from the host's share and the platform's fee, like a trip refund.
 * {@code refundReference}: the refund at the provider (opaque), for the reconciliation.
 */
@Externalized("carsharing.payments.mileage-charges::#{bookingId()}")
public record MileageChargeRefunded(UUID eventId, Instant occurredAt, UUID bookingId, UUID renterId, UUID hostId,
                                    long amountMinor, String currency, String refundReference, Instant refundedAt)
        implements DomainEvent {

    public static MileageChargeRefunded of(UUID bookingId, UUID renterId, UUID hostId, long amountMinor,
                                           String currency, String refundReference, Instant refundedAt) {
        return new MileageChargeRefunded(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, amountMinor,
                currency, refundReference, refundedAt);
    }
}
