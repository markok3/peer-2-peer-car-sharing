package com.carsharing.inspections.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * A renter reported new damage on a car in a completed inspection; it is now in the car's damage register.
 *
 * @param stage       {@code CHECK_IN} or {@code CHECK_OUT}
 * @param description the renter's note; {@code null} when none
 */
public record CarDamageReported(UUID eventId, Instant occurredAt, UUID damageId, UUID listingId, UUID hostId,
                                UUID renterId, UUID bookingId, String stage, String description, int photoCount,
                                Instant reportedAt) implements DomainEvent {

    public static CarDamageReported of(UUID damageId, UUID listingId, UUID hostId, UUID renterId, UUID bookingId,
                                       String stage, String description, int photoCount, Instant reportedAt) {
        return new CarDamageReported(UUID.randomUUID(), Instant.now(), damageId, listingId, hostId, renterId,
                bookingId, stage, description, photoCount, reportedAt);
    }
}
