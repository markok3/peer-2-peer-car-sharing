/**
 * Booking: renting a listed car for a period. Owns each car's calendar and enforces that bookings never overlap.
 * Downstream of Renters (who may rent) and Listing (what can be booked, by whom, at what price);
 * implements Listing's {@link com.carsharing.listing.ListingAvailability} port for date-aware search.
 */
@ApplicationModule(
        displayName = "Booking",
        allowedDependencies = {"shared", "renters :: events", "listing", "listing :: events"}
)
package com.carsharing.booking;

import org.springframework.modulith.ApplicationModule;
