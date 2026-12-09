package com.carsharing.renters.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The ID verification provider did not verify the renter's driver's license; the renter should check again.
 *
 * @param hint why, in words for the renter
 */
@Externalized("carsharing.renters.renter-accounts::#{renterId()}")
public record LicenseCheckNeedsRetry(UUID eventId, Instant occurredAt, UUID renterId, String hint)
        implements DomainEvent {

    public static LicenseCheckNeedsRetry of(UUID renterId, String hint) {
        return new LicenseCheckNeedsRetry(UUID.randomUUID(), Instant.now(), renterId, hint);
    }
}
