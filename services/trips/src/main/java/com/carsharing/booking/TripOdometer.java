package com.carsharing.booking;

/**
 * What the car's odometer read at the trip's check-in and check-out inspections (extra mileage v1), in kilometres.
 * Part of Booking's port {@link TripInspections}.
 */
public record TripOdometer(int pickUpKm, int returnKm) {
}
