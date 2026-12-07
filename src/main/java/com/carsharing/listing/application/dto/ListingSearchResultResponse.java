package com.carsharing.listing.application.dto;

/**
 * A public search hit: the listing as anyone may see it and how far it is from the searched point.
 *
 * @param airport an airport in the searched area where the host hands this car over, with its fee; {@code null} when
 *                none. When the car's own area is outside the search, it shows at this airport.
 */
public record ListingSearchResultResponse(PublicListingResponse listing, double distanceKm,
                                          PublicAirportDeliveryResponse airport) {
}
