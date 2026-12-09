package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.util.Objects;
import java.util.UUID;

/**
 * Where the renter picks the car up: the host's pin on the map (map location v1: the point the host confirmed, not a
 * geocoder's guess), the street address and city it was chosen from, and optional instructions to find the car there.
 *
 * @param pickupInstructions how to find the car at the spot (garage level, parking space); {@code null} when the host
 *                           gave none. Shown to the renter only once a trip is confirmed.
 */
@Embeddable
public record Location(double latitude, double longitude, String address, String city, String pickupInstructions) {

    public static final int MAX_PICKUP_INSTRUCTIONS_LENGTH = 500;

    private static final double EARTH_RADIUS_KM = 6371.0088;
    private static final double METERS_PER_DEGREE_LATITUDE = 111_320;

    public Location {
        Guard.isTrue(latitude >= -90 && latitude <= 90, "latitude must be between -90 and 90");
        Guard.isTrue(longitude >= -180 && longitude <= 180, "longitude must be between -180 and 180");
        address = Guard.notBlank(address, "address");
        city = Guard.notBlank(city, "city");
        pickupInstructions = Objects.isNull(pickupInstructions) || pickupInstructions.isBlank()
                ? null : pickupInstructions.strip();
        Guard.isTrue(Objects.isNull(pickupInstructions)
                        || pickupInstructions.length() <= MAX_PICKUP_INSTRUCTIONS_LENGTH,
                "pick-up instructions can be at most " + MAX_PICKUP_INSTRUCTIONS_LENGTH + " characters");
    }

    /**
     * Great-circle (haversine) distance in kilometres.
     */
    public double distanceKmTo(double otherLatitude, double otherLongitude) {
        return distanceKm(latitude, longitude, otherLatitude, otherLongitude);
    }

    /**
     * The area anyone may see before booking: this spot moved by a fixed offset of
     * {@value ApproximateLocation#MIN_OFFSET_METERS} to {@value ApproximateLocation#MAX_OFFSET_METERS} m, in a
     * direction and distance taken from {@code seed} (the listing id), so the same car always shows the same area and
     * repeated lookups cannot average the offset away. The area's radius always contains the real spot.
     */
    public ApproximateLocation approximate(UUID seed) {
        double bearing = Math.toRadians(Math.floorMod(seed.getMostSignificantBits(), 360));
        int spread = ApproximateLocation.MAX_OFFSET_METERS - ApproximateLocation.MIN_OFFSET_METERS;
        double meters = ApproximateLocation.MIN_OFFSET_METERS + Math.floorMod(seed.getLeastSignificantBits(), spread + 1);
        double dLat = meters * Math.cos(bearing) / METERS_PER_DEGREE_LATITUDE;
        double dLon = meters * Math.sin(bearing)
                / (METERS_PER_DEGREE_LATITUDE * Math.max(Math.cos(Math.toRadians(latitude)), 0.01));
        double shiftedLatitude = Math.clamp(latitude + dLat, -90, 90);
        double shiftedLongitude = ((longitude + dLon + 540) % 360) - 180;
        return new ApproximateLocation(shiftedLatitude, shiftedLongitude, city, ApproximateLocation.RADIUS_METERS);
    }

    static double distanceKm(double fromLatitude, double fromLongitude, double toLatitude, double toLongitude) {
        double dLat = Math.toRadians(toLatitude - fromLatitude);
        double dLon = Math.toRadians(toLongitude - fromLongitude);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(fromLatitude)) * Math.cos(Math.toRadians(toLatitude))
                * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }
}
