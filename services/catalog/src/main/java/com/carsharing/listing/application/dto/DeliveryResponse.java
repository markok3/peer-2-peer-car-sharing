package com.carsharing.listing.application.dto;

import java.util.List;

/**
 * How the host delivers the car (their own listing).
 *
 * @param address  {@code null} when the host does not deliver to addresses
 * @param airports empty when none
 */
public record DeliveryResponse(DeliveryOfferDto address, List<AirportDeliveryResponse> airports) {
}
