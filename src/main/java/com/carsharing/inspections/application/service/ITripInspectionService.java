package com.carsharing.inspections.application.service;

import com.carsharing.inspections.application.dto.AttachPhotoRequest;
import com.carsharing.inspections.application.dto.RecordDashboardRequest;
import com.carsharing.inspections.application.dto.ReportDamageRequest;
import com.carsharing.inspections.application.dto.TripInspectionResponse;
import java.util.List;
import com.carsharing.inspections.application.dto.ParkingSpotRequest;
import java.util.UUID;

/**
 * Use cases of Trip inspections: the renter inspects the car at pick-up and return; renter and host see the result.
 * {@code stage} is {@code check-in} or {@code check-out}.
 */
public interface ITripInspectionService {

    /** A trip's inspections (check-in, check-out), for its renter or host; empty when none was opened yet. */
    List<TripInspectionResponse> inspectionsOf(UUID actor, UUID bookingId);

    TripInspectionResponse get(UUID actor, UUID bookingId, String stage);

    /** The renter opens the inspection; opening it again returns the one already open (to resume). */
    TripInspectionResponse open(UUID actor, UUID bookingId, String stage);

    /** {@code slot}: {@code front}, {@code left}, {@code back}, {@code right}, {@code interior-front}, {@code interior-back} or {@code trunk}. */
    TripInspectionResponse photograph(UUID actor, UUID bookingId, String stage, String slot,
                                      AttachPhotoRequest request);

    TripInspectionResponse recordDashboard(UUID actor, UUID bookingId, String stage, RecordDashboardRequest request);

    TripInspectionResponse reportDamage(UUID actor, UUID bookingId, String stage, ReportDamageRequest request);

    TripInspectionResponse complete(UUID actor, UUID bookingId, String stage);

    /** Delivery v1, check-out of a delivered trip: where the renter left the car. */
    TripInspectionResponse markParkingSpot(UUID actor, UUID bookingId, String stage, ParkingSpotRequest request);
}
