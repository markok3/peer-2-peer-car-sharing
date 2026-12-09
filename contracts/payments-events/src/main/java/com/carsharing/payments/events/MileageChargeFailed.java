package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The automatic charge for a trip's extra kilometres failed (extra mileage v1): the bank refused it or wants the
 * renter to confirm it. The renter pays it on the trip's page; {@code reason} is the bank's, in words for the renter.
 */
@Externalized("carsharing.payments.mileage-charges::#{bookingId()}")
public record MileageChargeFailed(UUID eventId, Instant occurredAt, UUID bookingId, UUID renterId, UUID hostId,
                                  String carName, int extraKm, long amountMinor, String currency, String reason)
        implements DomainEvent {

    public static MileageChargeFailed of(UUID bookingId, UUID renterId, UUID hostId, String carName, int extraKm,
                                         long amountMinor, String currency, String reason) {
        return new MileageChargeFailed(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, carName, extraKm,
                amountMinor, currency, reason);
    }
}
