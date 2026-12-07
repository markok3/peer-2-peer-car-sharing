package com.carsharing.inspections.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * The renter finished inspecting the car: at pick-up ({@code stage = "CHECK_IN"}) or at return ({@code "CHECK_OUT"}).
 * Its new damage enters the car's damage register ({@link CarDamageReported} for each).
 *
 * @param listingId        the car; {@code null} for inspections opened before the damage register
 * @param odometerKm       the odometer reading the renter entered with the dashboard photo
 * @param fuelLevelEighths the fuel level in eighths of a tank, 0 (empty) to 8 (full)
 * @param damageFound      whether the renter reported damage (known or new)
 * @param photoCount       how many photos the inspection holds, damage photos included
 * @param newDamageCount   new damages the renter reported
 * @param stillThereCount  known damages of the car the renter confirmed are still there
 */
public record TripInspectionCompleted(UUID eventId, Instant occurredAt, UUID inspectionId, UUID bookingId,
                                      UUID listingId, String stage, UUID renterId, UUID hostId, int odometerKm,
                                      int fuelLevelEighths, boolean damageFound, int photoCount, int newDamageCount,
                                      int stillThereCount, Instant completedAt) implements DomainEvent {

    public static TripInspectionCompleted of(UUID inspectionId, UUID bookingId, UUID listingId, String stage,
                                             UUID renterId, UUID hostId, int odometerKm, int fuelLevelEighths,
                                             boolean damageFound, int photoCount, int newDamageCount,
                                             int stillThereCount, Instant completedAt) {
        return new TripInspectionCompleted(UUID.randomUUID(), Instant.now(), inspectionId, bookingId, listingId,
                stage, renterId, hostId, odometerKm, fuelLevelEighths, damageFound, photoCount, newDamageCount,
                stillThereCount, completedAt);
    }
}
