package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter left the security deposit on their card (security deposit v1): the trip can start. {@code holdUntil}:
 * until when the card network keeps the hold (it is renewed before that while the deposit is needed).
 */
@Externalized("carsharing.payments.security-deposits::#{bookingId()}")
public record SecurityDepositHeld(
        UUID eventId,
        Instant occurredAt,
        UUID bookingId,
        UUID renterId,
        UUID hostId,
        String carName,
        long amountMinor,
        String currency,
        String cardLast4,
        Instant holdUntil
) implements DomainEvent {

    public static SecurityDepositHeld of(UUID bookingId, UUID renterId, UUID hostId, String carName, long amountMinor, String currency, String cardLast4, Instant holdUntil) {
        return new SecurityDepositHeld(UUID.randomUUID(), Instant.now(), bookingId, renterId, hostId, carName, amountMinor, currency, cardLast4, holdUntil);
    }
}
