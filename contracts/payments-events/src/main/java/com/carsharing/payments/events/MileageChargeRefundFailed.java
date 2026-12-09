package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The refund our team decided for a disputed mileage charge failed at the provider (extra mileage v1): the renter is
 * still owed it. Support opens a staff-only case.
 */
@Externalized("carsharing.payments.mileage-charges::#{bookingId()}")
public record MileageChargeRefundFailed(UUID eventId, Instant occurredAt, UUID bookingId, UUID renterId,
                                        long amountMinor, String currency, String reason) implements DomainEvent {

    public static MileageChargeRefundFailed of(UUID bookingId, UUID renterId, long amountMinor, String currency,
                                               String reason) {
        return new MileageChargeRefundFailed(UUID.randomUUID(), Instant.now(), bookingId, renterId, amountMinor,
                currency, reason);
    }
}
