package com.carsharing.listing.application.service;

import com.carsharing.listing.domain.enums.Airport;
import com.carsharing.listing.domain.model.DeliveryEstimate;
import com.carsharing.listing.domain.model.Listing;
import java.util.Objects;

/**
 * A search hit: the listing and how far its public area is from the searched point.
 *
 * @param airport  an airport in the searched area the host hands the car over at, or {@code null}
 * @param delivery the host delivers to the searched point: distance and fee, or {@code null}
 */
public record ListingMatch(Listing listing, double distanceKm, Airport airport, DeliveryEstimate delivery) {

    /**
     * How far the renter goes to get the car, for sorting: nothing when it is brought to them, the airport's distance
     * when it is handed over there, else the car's own distance.
     */
    public double reachKm(double airportDistanceKm) {
        if (Objects.nonNull(delivery)) {
            return 0;
        }
        return Objects.nonNull(airport) ? Math.min(distanceKm, airportDistanceKm) : distanceKm;
    }
}
