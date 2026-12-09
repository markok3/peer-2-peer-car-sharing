package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A trip went over its kilometre allowance and the renter owes {@code amountMinor} for {@code extraKm} kilometres
 * (extra mileage v1). Payments charges it at once when the renter agreed to it at checkout; otherwise, or when the
 * bank refused ({@link MileageChargeFailed}), the renter pays it on the trip's page. The renter may dispute it until
 * {@code disputeUntil}. {@code autoCharge}: whether the renter agreed at checkout that it is charged at once.
 */
@Externalized("carsharing.payments.mileage-charges::#{bookingId()}")
public record MileageChargeOpened(UUID eventId, Instant occurredAt, UUID bookingId, UUID renterId, UUID hostId,
                                  String carName, int drivenKm, int includedKm, int extraKm, long feePerKmMinor,
                                  long amountMinor, String currency, Instant disputeUntil, boolean autoCharge)
        implements DomainEvent {

    public static MileageChargeOpened of(UUID bookingId, UUID renterId, UUID hostId, String carName, int drivenKm,
                                         int includedKm, int extraKm, long feePerKmMinor, long amountMinor,
                                         String currency, Instant disputeUntil, boolean autoCharge) {
        return new MileageChargeOpened(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, carName,
                drivenKm, includedKm, extraKm, feePerKmMinor, amountMinor, currency, disputeUntil, autoCharge);
    }
}
