/**
 * Booking: renting a listed car for a period. Owns each car's calendar and enforces that bookings never overlap.
 * Downstream of Renters (who may rent) and Listing (what can be booked, by whom, at what price);
 * answers the catalog service's date-aware search over {@code /internal/v1/car-availability} (Listing's port
 * {@code listing.ListingAvailability}, migration step 9).
 * Asks Trip inspections, through its own port {@link com.carsharing.booking.TripInspections}, whether the renter
 * inspected the car before a trip starts or ends, and answers its open host services {@link com.carsharing.booking.Trips}
 * and {@link com.carsharing.booking.TripQuotes}. A booking needs an authorized payment hold, which Booking asks for
 * through its own port {@link com.carsharing.booking.PaymentAuthorizations} (implemented by Payments). Keeps a copy of
 * hosts' first names and profile photos from Hosts' {@code HostPublicProfileChanged} for the renter's trips.
 */
@ApplicationModule(
        displayName = "Booking",
        allowedDependencies = {"shared", "renters :: events", "listing :: events", "hosts :: events"}
)
package com.carsharing.booking;

import org.springframework.modulith.ApplicationModule;
