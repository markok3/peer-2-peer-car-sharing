package com.carsharing.balances.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/** The host's payout account can receive money now (onboarding finished, or the provider lifted a restriction). */
public record PayoutAccountReady(UUID eventId, Instant occurredAt, UUID hostId) implements DomainEvent {

    public static PayoutAccountReady of(UUID hostId) {
        return new PayoutAccountReady(UUID.randomUUID(), Instant.now(), hostId);
    }
}
