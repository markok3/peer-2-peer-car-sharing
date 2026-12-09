package com.carsharing.listing.application.dto;

/**
 * An airport handover as the host set it.
 *
 * @param airport  IATA code
 * @param handover MEET_AT_ARRIVALS or AIRPORT_CAR_PARK
 */
public record AirportDeliveryResponse(String airport, String name, String city, FeeDto fee, String handover,
                                      String instructions) {
}
