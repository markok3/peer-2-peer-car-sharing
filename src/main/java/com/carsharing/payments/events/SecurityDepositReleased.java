package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The security deposit was let go (security deposit v1): 24 hours after the return without a claim, the booking was
 * cancelled, or the claim it was kept for ended without money owed. {@code refundMinor}: money that had been taken
 * to secure a claim and goes back to the renter's card (0 when only a hold was released).
 */
@Externalized("carsharing.payments.security-deposits::#{bookingId()}")
public record SecurityDepositReleased(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID renterId,
        UUID hostId,
        String carName,
        long amountMinor,
        String currency,
        long refundMinor,
        String reason
) implements DomainEvent {

    public static SecurityDepositReleased of(UUID bookingId, UUID renterId, UUID hostId, String carName, long amountMinor, String currency, long refundMinor, String reason) {
        return new SecurityDepositReleased(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, carName, amountMinor, currency, refundMinor, reason);
    }
}
