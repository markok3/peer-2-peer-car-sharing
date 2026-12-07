package com.carsharing.listing.application.dto;

/**
 * An airport where the host hands the car over, as anyone may see it (the host's instructions come with a booking).
 *
 * @param airport   IATA code
 * @param latitude  the airport's terminal, where airport cars show on the map
 * @param handover  MEET_AT_ARRIVALS or AIRPORT_CAR_PARK
 */
public record PublicAirportDeliveryResponse(String airport, String name, String city, double latitude,
                                            double longitude, FeeDto fee, String handover) {
}
