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
 * @param damageFound        {@code null} until the damage step is answered
 * @param completedSteps     {@code EXTERIOR}, {@code INTERIOR}, {@code DASHBOARD}, {@code DAMAGE}, in flow order
 * @param missing            what is still missing before it can be completed, in words for the renter
 */
public record TripInspectionResponse(
        UUID id,
        UUID bookingId,
        String stage,
        String status,
        List<InspectionPhotoResponse> photos,
        Integer odometerKm,
        Integer fuelLevelEighths,
        Integer odometerAtPickUpKm,
        Boolean damageFound,
        String damageDescription,
        List<String> completedSteps,
        List<String> missing,
        Instant startedAt,
        Instant completedAt
) {
}
