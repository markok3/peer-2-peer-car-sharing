package com.carsharing.inspections.application.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * An inspection of a trip, for its renter (to fill it in) and its host (to see the car's condition).
 *
 * @param stage              {@code CHECK_IN} or {@code CHECK_OUT}
 * @param status             {@code IN_PROGRESS} or {@code COMPLETED}
 * @param odometerAtPickUpKm check-out only: the odometer at pick-up, the lowest reading allowed
 * @param listingId          the car; {@code null} on inspections opened before the damage register
 * @param damageFound        {@code null} until the damage step is answered
 * @param stillThereIds      known damage of the car (register ids) the renter confirmed is still there
 * @param newDamages         damage the renter found that was not known; enters the register on completion
 * @param completedSteps     {@code EXTERIOR}, {@code INTERIOR}, {@code DASHBOARD}, {@code DAMAGE}, in flow order
 * @param missing            what is still missing before it can be completed, in words for the renter
 * @param parkingSpotRequired delivery v1: the check-out of a delivered trip asks where the car was left
 * @param parkingPhotoRequired delivery v1: an airport return needs a photo of where the car was left
 * @param parkingSpot        where the renter left a delivered car (its photo is the {@code PARKING} photo)
 */
public record TripInspectionResponse(
        UUID id,
        UUID bookingId,
        UUID listingId,
        String stage,
        String status,
        List<InspectionPhotoResponse> photos,
        Integer odometerKm,
        Integer fuelLevelEighths,
        Integer odometerAtPickUpKm,
        Boolean damageFound,
        List<UUID> stillThereIds,
        List<NewDamageResponse> newDamages,
        List<String> completedSteps,
        List<String> missing,
        boolean parkingSpotRequired,
        boolean parkingPhotoRequired,
        ParkingSpotResponse parkingSpot,
        Instant startedAt,
        Instant completedAt
) {
}
