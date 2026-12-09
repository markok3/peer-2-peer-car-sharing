package com.carsharing.listing.domain.model;

/**
 * The area around a car's pick-up spot that anyone may see before booking (like Airbnb's general location): a point
 * near the spot and a radius that contains it. Computed from {@link Location#approximate}, never stored.
 *
 * @param radiusMeters the circle to draw around the point; the real spot is always inside it
 */
public record ApproximateLocation(double latitude, double longitude, String city, int radiusMeters) {

    static final int MIN_OFFSET_METERS = 200;
    static final int MAX_OFFSET_METERS = 500;
    static final int RADIUS_METERS = 600;

    public double distanceKmTo(double otherLatitude, double otherLongitude) {
        return Location.distanceKm(latitude, longitude, otherLatitude, otherLongitude);
    }
}
