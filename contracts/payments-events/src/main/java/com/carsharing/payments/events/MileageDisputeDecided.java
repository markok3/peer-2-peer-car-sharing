package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * Our team decided the renter's dispute of a trip's extra kilometres (extra mileage v1). {@code outcome}:
 * {@code UPHELD} (the renter owes it all), {@code REDUCED} (they owe {@code owedMinor}) or {@code CANCELLED} (they
 * owe nothing). {@code refundMinor} goes back to the card when it was already charged ({@code MileageChargeRefunded}
 * once sent). {@code note} is what both sides read. Notifications tells both sides; Balances lets the host's share
 * go on.
 */
@Externalized("carsharing.payments.mileage-charges::#{bookingId()}")
public record MileageDisputeDecided(UUID eventId, Instant occurredAt, UUID bookingId, UUID renterId, UUID hostId,
                                    String carName, String outcome, long amountMinor, long owedMinor,
                                    long refundMinor, String currency, String note, UUID decidedBy,
                                    Instant decidedAt) implements DomainEvent {

    public static MileageDisputeDecided of(UUID bookingId, UUID renterId, UUID hostId, String carName,
                                           String outcome, long amountMinor, long owedMinor, long refundMinor,
                                           String currency, String note, UUID decidedBy, Instant decidedAt) {
        return new MileageDisputeDecided(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, carName,
                outcome, amountMinor, owedMinor, refundMinor, currency, note, decidedBy, decidedAt);
    }
}
