package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.Objects;

/**
 * Where the renter wants the car (not persisted): an airport the host hands it over at, by code, or an address with
 * the pin the renter confirmed on the map.
 *
 * @param airportCode an airport's IATA code, or {@code null} for an address
 * @param address     the address as the renter chose it; {@code null} for an airport
 */
public record DeliveryPoint(String airportCode, String address, Double latitude, Double longitude) {

    public static final int MAX_ADDRESS = 300;

    public DeliveryPoint {
        if (Objects.nonNull(airportCode) && !airportCode.isBlank()) {
            airportCode = airportCode.strip().toUpperCase();
            address = null;
            latitude = null;
            longitude = null;
        } else {
            airportCode = null;
            address = Guard.notBlank(address, "delivery address").strip();
            Guard.isTrue(address.length() <= MAX_ADDRESS,
                    "the delivery address must be at most " + MAX_ADDRESS + " characters");
            Guard.notNull(latitude, "delivery latitude");
            Guard.notNull(longitude, "delivery longitude");
            Guard.isTrue(latitude >= -90 && latitude <= 90, "latitude must be between -90 and 90");
            Guard.isTrue(longitude >= -180 && longitude <= 180, "longitude must be between -180 and 180");
        }
    }

    public boolean isAirport() {
        return Objects.nonNull(airportCode);
    }
}
