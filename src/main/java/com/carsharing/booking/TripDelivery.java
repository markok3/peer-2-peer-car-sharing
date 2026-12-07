package com.carsharing.booking;

/**
 * Published language of {@link TripQuotes} (delivery v1): where the renter wants the car. Plain values only.
 *
 * @param airportCode an airport's IATA code; {@code null} for an address
 * @param address     the address the renter chose; {@code null} for an airport
 * @param latitude    the renter's pin at the address; {@code null} for an airport
 */
public record TripDelivery(String airportCode, String address, Double latitude, Double longitude) {
}
