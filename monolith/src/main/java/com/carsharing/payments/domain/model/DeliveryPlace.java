package com.carsharing.payments.domain.model;

import jakarta.persistence.Embeddable;

/**
 * Delivery v1: the place a trip payment was quoted for (Booking prices the delivery; Payments keeps where, so Booking
 * can check the hold is for the same place). Either an airport code or the address pin.
 *
 * @param airportCode an airport's IATA code; {@code null} for an address
 * @param address     the renter's address; {@code null} for an airport
 */
@Embeddable
public record DeliveryPlace(String airportCode, String address, Double latitude, Double longitude) {
}
