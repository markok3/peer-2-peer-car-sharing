package com.carsharing.booking.application.dto;

import java.util.UUID;

/** Whether a renter has the car on a started trip right now (car removal v1, Listing's port {@code TripsUnderWay}). */
public record TripUnderWayResponse(UUID listingId, boolean tripUnderWay) {
}
