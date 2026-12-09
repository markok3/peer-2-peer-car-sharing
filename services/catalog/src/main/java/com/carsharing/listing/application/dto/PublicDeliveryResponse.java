package com.carsharing.listing.application.dto;

import java.util.List;

/**
 * How the host delivers the car, as anyone may see it: the radius and the fees, never the car's spot. The renter's
 * own fee comes from Booking's delivery quote.
 *
 * @param address  {@code null} when the host does not deliver to addresses
 * @param airports empty when none
 */
public record PublicDeliveryResponse(DeliveryOfferDto address, List<PublicAirportDeliveryResponse> airports) {
}
