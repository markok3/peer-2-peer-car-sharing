package com.carsharing.claims.application.port;

import com.carsharing.claims.domain.model.BookingId;
import com.carsharing.claims.domain.model.ReportedDamage;
import java.util.List;

/**
 * Damage claims' own port to the damage renters reported in a trip's inspections. Implemented by the anticorruption
 * layer {@code infrastructure.inspections.InspectionsTripDamageDirectory}, the only class that talks to Trip
 * inspections.
 */
public interface ITripDamageDirectory {

    /** The damage reported in the trip's check-in and check-out, oldest first. */
    List<ReportedDamage> damageReportedIn(BookingId bookingId);
}
