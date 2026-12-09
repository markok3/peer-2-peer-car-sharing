package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.Transmission;

public record CarResponse(String make, String model, int year, String vin, Transmission transmission) {
}
