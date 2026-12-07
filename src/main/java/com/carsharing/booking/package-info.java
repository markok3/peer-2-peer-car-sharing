/**
 * Booking: renting a listed car for a period. Owns each car's calendar and enforces that bookings never overlap.
 * Downstream of Renters (who may rent) and Listing (what can be booked, by whom, at what price);
 * implements Listing's {@link com.carsharing.listing.ListingAvailability} port for date-aware search.
 * Asks Trip inspections, through its own port {@link com.carsharing.booking.TripInspections}, whether the renter
 * inspected the car before a trip starts or ends, and answers its open host service {@link com.carsharing.booking.Trips}.
 */
@ApplicationModule(
        displayName = "Booking",
        allowedDependencies = {"shared", "renters :: events", "listing", "listing :: events"}
)
package com.carsharing.booking;

import org.springframework.modulith.ApplicationModule;
