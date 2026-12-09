package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter's card was charged for the kilometres a trip went over its allowance (extra mileage v1). Balances books
 * the host's share like a trip's; Notifications tells both sides. {@code chargeReference}: the charged money at the
 * provider (opaque), the source of the host's payout. {@code automatic} when it was charged at check-out without the
 * renter (as they agreed when they booked).
 */
@Externalized("carsharing.payments.mileage-charges::#{bookingId()}")
public record MileageChargePaid(UUID eventId, Instant occurredAt, UUID bookingId, UUID renterId, UUID hostId,
                                String carName, int extraKm, long amountMinor, String currency,
                                String chargeReference, Instant paidAt, boolean automatic) implements DomainEvent {

    public static MileageChargePaid of(UUID bookingId, UUID renterId, UUID hostId, String carName, int extraKm,
                                       long amountMinor, String currency, String chargeReference, Instant paidAt,
                                       boolean automatic) {
        return new MileageChargePaid(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, carName, extraKm,
                amountMinor, currency, chargeReference, paidAt, automatic);
    }
}
