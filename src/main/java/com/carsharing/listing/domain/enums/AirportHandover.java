package com.carsharing.listing.domain.enums;

/** How the host hands the car over at an airport. */
public enum AirportHandover {
    /** The host meets the renter in the arrivals hall and hands over the keys. */
    MEET_AT_ARRIVALS,
    /** The car waits in the airport car park; the host sends the spot, a photo and how to get the key (a lockbox). */
    AIRPORT_CAR_PARK
}
