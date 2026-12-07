package com.carsharing.booking.domain.model;

import jakarta.persistence.Embeddable;

/**
 * Booking's local copy of what a trip shows about the car: its name, cover thumbnail, city and pick-up address.
 * Filled from Listing's events and copied onto each booking when it is placed, so a trip keeps the car as it was.
 *
 * @param thumbnailUrl {@code null} when the car has no processed photo
 */
@Embeddable
public record CarSummary(String carName, String thumbnailUrl, String city, String pickupAddress) {
}
