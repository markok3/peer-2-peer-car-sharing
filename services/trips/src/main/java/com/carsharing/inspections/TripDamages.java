package com.carsharing.inspections;

import java.util.List;
import java.util.UUID;

/**
 * Open host service of Trip inspections (support v6, slice 3): the damage renters reported in a trip's inspections,
 * for modules that act on a trip's damage (Damage claims checks that a claim points only at damage from its own trip
 * and keeps a copy of it). Read-only, answered from this module's own damage register. In-process today; a REST
 * endpoint once Trip inspections is its own service.
 */
public interface TripDamages {

    /** Damage reported in the booking's check-in and check-out, oldest first; empty when there is none. */
    List<TripDamageSnapshot> damageReportedIn(UUID bookingId);
}
