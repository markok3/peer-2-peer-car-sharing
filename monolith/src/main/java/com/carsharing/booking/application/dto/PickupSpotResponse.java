package com.carsharing.booking.application.dto;

/**
 * Where a confirmed trip's car is picked up and returned: the host's pin and how to find the car there.
 *
 * @param instructions {@code null} when the host gave none
 */
public record PickupSpotResponse(double latitude, double longitude, String instructions) {
}
