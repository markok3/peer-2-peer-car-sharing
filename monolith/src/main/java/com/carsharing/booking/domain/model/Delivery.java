package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.Embeddable;
import java.util.Objects;

/**
 * Value object (delivery v1): where the host brings the car for a booking and collects it, and what that costs, as
 * quoted when the renter booked ({@link CarCalendar#quoteDelivery}). Part of the booking's price.
 *
 * @param airportCode  the airport's IATA code; {@code null} for delivery to an address
 * @param address      the renter's address, or the airport's name
 * @param latitude     the renter's pin, or the airport's terminal
 * @param distanceKm   address delivery: whole kilometres from the car's spot, rounded up; {@code null} at an airport
 * @param handover     airport only: MEET_AT_ARRIVALS or AIRPORT_CAR_PARK
 * @param instructions airport only: the host's instructions, may be {@code null}
 */
@Embeddable
public record Delivery(String airportCode, String address, Double latitude, Double longitude, Integer distanceKm,
                       Money fee, String handover, String instructions) {

    private static final double EARTH_RADIUS_KM = 6371.0088;
    private static final double SAME_POINT = 1e-6;

    public Delivery {
        Guard.notBlank(address, "address");
        Guard.notNull(latitude, "latitude");
        Guard.notNull(longitude, "longitude");
        Guard.notNull(fee, "fee");
    }

    static Delivery toAddress(DeliveryPoint point, int distanceKm, Money fee) {
        return new Delivery(null, point.address(), point.latitude(), point.longitude(), distanceKm, fee, null, null);
    }

    static Delivery atAirport(AirportTerms airport) {
        return new Delivery(airport.code(), airport.name(), airport.latitude(), airport.longitude(), null,
                airport.fee(), airport.handover(), airport.instructions());
    }

    public boolean isAirport() {
        return Objects.nonNull(airportCode);
    }

    /** Whether a payment hold made for this delivery point is for the same place. */
    public boolean isAt(String otherAirportCode, Double otherLatitude, Double otherLongitude) {
        if (isAirport()) {
            return airportCode.equals(otherAirportCode);
        }
        return Objects.isNull(otherAirportCode) && Objects.nonNull(otherLatitude) && Objects.nonNull(otherLongitude)
                && Math.abs(latitude - otherLatitude) < SAME_POINT && Math.abs(longitude - otherLongitude) < SAME_POINT;
    }

    /** Great-circle distance in kilometres. */
    static double distanceKm(double fromLatitude, double fromLongitude, double toLatitude, double toLongitude) {
        double dLat = Math.toRadians(toLatitude - fromLatitude);
        double dLon = Math.toRadians(toLongitude - fromLongitude);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(fromLatitude)) * Math.cos(Math.toRadians(toLatitude))
                * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(a));
    }
}
