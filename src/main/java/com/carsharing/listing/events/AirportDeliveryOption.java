package com.carsharing.listing.events;

import com.carsharing.shared.domain.Money;

/**
 * Published language: an airport the host hands the car over at, with what Booking needs to quote and show it.
 *
 * @param code         IATA code, for example SKP
 * @param handover     MEET_AT_ARRIVALS or AIRPORT_CAR_PARK
 * @param instructions the host's instructions for the renter, {@code null} when none
 */
public record AirportDeliveryOption(String code, String name, double latitude, double longitude, Money fee,
                                    String handover, String instructions) {
}
