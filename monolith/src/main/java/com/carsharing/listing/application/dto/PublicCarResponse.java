package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.Transmission;

/**
 * The car of a public listing, without its VIN.
 */
public record PublicCarResponse(String make, String model, int year, Transmission transmission) {
}
