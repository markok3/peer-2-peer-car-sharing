package com.carsharing.inspections.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The renter finished inspecting the car: at pick-up ({@code stage = "CHECK_IN"}) or at return ({@code "CHECK_OUT"}).
 *
 * @param odometerKm       the odometer reading the renter entered with the dashboard photo
 * @param fuelLevelEighths the fuel level in eighths of a tank, 0 (empty) to 8 (full)
 * @param damageFound      whether the renter reported damage
 * @param photoCount       how many photos the inspection holds, damage photos included
 */
public record TripInspectionCompleted(UUID eventId, Instant occurredAt, UUID inspectionId, UUID bookingId,
                                      String stage, UUID renterId, UUID hostId, int odometerKm,
                                      int fuelLevelEighths, boolean damageFound, int photoCount,
                                      Instant completedAt) implements DomainEvent {

    public static TripInspectionCompleted of(UUID inspectionId, UUID bookingId, String stage, UUID renterId,
                                             UUID hostId, int odometerKm, int fuelLevelEighths, boolean damageFound,
                                             int photoCount, Instant completedAt) {
        return new TripInspectionCompleted(UUID.randomUUID(), Instant.now(), inspectionId, bookingId, stage,
                renterId, hostId, odometerKm, fuelLevelEighths, damageFound, photoCount, completedAt);
    }
}
