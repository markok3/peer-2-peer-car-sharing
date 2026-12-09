package com.carsharing.inspections.application.dto;

/**
 * Where the renter left a delivered car (delivery v1). The photo is the inspection's {@code PARKING} photo.
 */
public record ParkingSpotResponse(double latitude, double longitude, String note) {
}
