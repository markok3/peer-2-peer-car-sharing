package com.carsharing.listing.application.dto;

/**
 * A public search hit: the listing as anyone may see it and how far it is from the searched point. The listing's
 * location is always the car's own public area, also for cars that come to the searched area.
 *
 * @param distanceKm from the searched point to the car's own area
 * @param airport    an airport in the searched area where the host hands this car over, with its fee; {@code null}
 *                   when none
 * @param delivery   the host delivers to the searched point, with an estimated fee; {@code null} when not
 * @param datesChecked {@code false} only when dates were asked and Booking did not answer in time (migration D2): the
 *                   car is shown without knowing whether it is free; the dates are confirmed when booking
 */
public record ListingSearchResultResponse(PublicListingResponse listing, double distanceKm,
                                          PublicAirportDeliveryResponse airport,
                                          PublicDeliveryEstimateResponse delivery,
                                          boolean datesChecked) {
}
