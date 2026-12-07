package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;

/**
 * The specs of a public listing, without the plate number.
 */
public record PublicSpecsResponse(BodyType bodyType, FuelType fuelType, int seats, int doors) {
}
