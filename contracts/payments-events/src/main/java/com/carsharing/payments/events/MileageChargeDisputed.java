package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter disputes the charge for a trip's extra kilometres (extra mileage v1), with their reason. Our team
 * decides ({@link MileageDisputeDecided}): Support opens a case for it, Notifications tells the host, and Balances
 * holds the host's share of a paid charge until then. {@code paid}: whether the card was already charged.
 */
@Externalized("carsharing.payments.mileage-charges::#{bookingId()}")
public record MileageChargeDisputed(UUID eventId, Instant occurredAt, UUID bookingId, UUID renterId, UUID hostId,
                                    String carName, int pickUpOdometerKm, int returnOdometerKm, int drivenKm,
                                    int includedKm, int extraKm, long amountMinor, String currency, String reason,
                                    boolean paid, Instant disputedAt) implements DomainEvent {

    public static MileageChargeDisputed of(UUID bookingId, UUID renterId, UUID hostId, String carName,
                                           int pickUpOdometerKm, int returnOdometerKm, int drivenKm, int includedKm,
                                           int extraKm, long amountMinor, String currency, String reason,
                                           boolean paid, Instant disputedAt) {
        return new MileageChargeDisputed(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, carName,
                pickUpOdometerKm, returnOdometerKm, drivenKm, includedKm, extraKm, amountMinor, currency, reason,
                paid, disputedAt);
    }
}
