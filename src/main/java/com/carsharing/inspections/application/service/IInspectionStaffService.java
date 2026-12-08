package com.carsharing.inspections.application.service;

import com.carsharing.inspections.application.dto.CarDamageResponse;
import com.carsharing.inspections.application.dto.TripInspectionResponse;
import java.util.List;
import java.util.UUID;

/** Staff read inspections and damage as evidence (support v6); they never change them. */
public interface IInspectionStaffService {

    /** A trip's check-in and check-out; empty when none was opened. */
    List<TripInspectionResponse> inspectionsOf(UUID bookingId);

    /** Every damage reported on the car, repaired too, newest first. */
    List<CarDamageResponse> damageHistoryOf(UUID listingId);
}
