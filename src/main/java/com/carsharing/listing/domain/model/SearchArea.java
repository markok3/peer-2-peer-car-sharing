package com.carsharing.listing.domain.model;

import com.carsharing.listing.domain.enums.Airport;
import com.carsharing.shared.domain.Guard;
import java.util.List;

/**
 * Where a renter is looking for a car: a circle of {@code radiusKm} around a point. Not persisted.
 * <p>
 * Searching is two-phase: the repository narrows the candidates with the cheap bounding box around the circle
 * ({@link #minLatitude()} ... {@link #maxLongitude()}), then {@link #distanceKmTo(Location)} and {@link #covers(double)}
 * keep only the cars really inside the circle.
 */
public record SearchArea(double latitude, double longitude, double radiusKm) {

    public static final double MAX_RADIUS_KM = 200;

    private static final double KM_PER_DEGREE_LATITUDE = 111.32;

    public SearchArea {
        Guard.isTrue(latitude >= -90 && latitude <= 90, "latitude must be between -90 and 90");
        Guard.isTrue(longitude >= -180 && longitude <= 180, "longitude must be between -180 and 180");
        Guard.isTrue(radiusKm > 0 && radiusKm <= MAX_RADIUS_KM,
                "radiusKm must be above 0 and at most " + (int) MAX_RADIUS_KM);
    }

    public double minLatitude() {
        return latitude - latitudeDelta();
    }

    public double maxLatitude() {
        return latitude + latitudeDelta();
    }

    public double minLongitude() {
        return longitude - longitudeDelta();
    }

    public double maxLongitude() {
        return longitude + longitudeDelta();
    }

    /**
     * Great-circle distance from the centre of the area to the car's location.
     */
    public double distanceKmTo(Location location) {
        return location.distanceKmTo(latitude, longitude);
    }

    /**
     * Great-circle distance from the centre of the area to the car's public area (what search results show, so
     * repeated searches cannot narrow down the real spot).
     */
    public double distanceKmTo(ApproximateLocation location) {
        return location.distanceKmTo(latitude, longitude);
    }

    /** Great-circle distance from the centre of the area to an airport's terminal. */
    public double distanceKmTo(Airport airport) {
        return Location.distanceKm(latitude, longitude, airport.latitude(), airport.longitude());
    }

    /** The airports inside the area (searching "Skopje Airport" finds the cars handed over there). */
    public List<Airport> airportsInside() {
        return Airport.matching(airport -> covers(distanceKmTo(airport)));
    }

    public boolean covers(double distanceKm) {
        return distanceKm <= radiusKm;
    }

    private double latitudeDelta() {
        return radiusKm / KM_PER_DEGREE_LATITUDE;
    }

    /** A degree of longitude shrinks towards the poles; the floor keeps the box finite near them. */
    private double longitudeDelta() {
        return radiusKm / (KM_PER_DEGREE_LATITUDE * Math.max(Math.cos(Math.toRadians(latitude)), 0.01));
    }
}
