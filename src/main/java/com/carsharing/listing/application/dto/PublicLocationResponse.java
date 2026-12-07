package com.carsharing.listing.application.dto;

/**
 * Where a public listing's car is picked up: the city and the map position, without the street address.
 */
public record PublicLocationResponse(double latitude, double longitude, String city) {
}
