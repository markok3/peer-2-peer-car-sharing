package com.carsharing.listing.application.dto;

/**
 * Where a public listing's car is picked up, as anyone may see it before booking: the city and an area on the map (a
 * point near the pick-up spot and a radius that contains it), never the street address or the exact spot.
 *
 * @param radiusMeters the circle to draw around the point
 */
public record PublicLocationResponse(double latitude, double longitude, String city, int radiusMeters) {
}
