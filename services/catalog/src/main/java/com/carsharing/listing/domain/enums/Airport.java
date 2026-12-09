package com.carsharing.listing.domain.enums;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * Airports a host may hand the car over at (delivery v1). A fixed list, by IATA code: hosts pick from it, they never
 * type an airport. The point is the passenger terminal; it is where airport cars show on the search map.
 */
public enum Airport {
    SKP("Skopje International Airport", "Skopje", 41.961622, 21.621381),
    OHD("Ohrid St. Paul the Apostle Airport", "Ohrid", 41.179956, 20.742325);

    private final String displayName;
    private final String city;
    private final double latitude;
    private final double longitude;

    Airport(String displayName, String city, double latitude, double longitude) {
        this.displayName = displayName;
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String displayName() {
        return displayName;
    }

    public String city() {
        return city;
    }

    public double latitude() {
        return latitude;
    }

    public double longitude() {
        return longitude;
    }

    public static List<Airport> matching(Predicate<Airport> condition) {
        return Arrays.stream(values()).filter(condition).toList();
    }
}
