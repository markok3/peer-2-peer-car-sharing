/**
 * Trip inspections: the renter's guided inspection of the car at pick-up (check-in) and at return (check-out):
 * exterior and interior photos, the dashboard with odometer and fuel level, and any damage found. The shared record
 * of the car's condition for renter and host, and the place damage claims will grow from.
 * <p>
 * Downstream of Booking (Customer/Supplier, context map decisions v1): keeps a local copy of each booked trip
 * ({@code Trip}) from Booking's events and never asks Booking, and implements Booking's port
 * {@link com.carsharing.booking.TripInspections}, which Booking asks before a trip starts or ends (Booking never
 * depends on this module). Keeps a local copy of renters'
 * processed public images from {@code media :: events}. Own schema {@code inspections}; publishes
 * {@code TripInspectionCompleted}.
 */
@ApplicationModule(
        displayName = "Trip inspections",
        allowedDependencies = {"shared", "booking", "booking :: events", "media :: events"}
)
package com.carsharing.inspections;

import org.springframework.modulith.ApplicationModule;
