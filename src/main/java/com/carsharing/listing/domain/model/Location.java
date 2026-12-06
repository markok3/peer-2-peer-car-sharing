package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import org.jmolecules.ddd.types.ValueObject;

/**
 * Where the renter picks the car up.
 */
public record Location(double latitude, double longitude, String address, String city)
        implements ValueObject {

    private static final double EARTH_RADIUS_KM = 6371.0088;

    public Location {
        Guard.isTrue(latitude >= -90 && latitude <= 90, "latitude must be between -90 and 90");
        Guard.isTrue(longitude >= -180 && longitude <= 180, "longitude must be between -180 and 180");
        address = Guard.notBlank(address, "address");
        city = Guard.notBlank(city, "city");
    }

    /**
     * Great-circle (haversine) distance in kilometres.
     */
    public double distanceKmTo(double otherLatitude, double otherLongitude) {
        double dLat = Math.toRadians(otherLatitude - latitude);
        double dLon = Math.toRadians(otherLongitude - longitude);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(latitude)) * Math.cos(Math.toRadians(otherLatitude))
                * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }
}
