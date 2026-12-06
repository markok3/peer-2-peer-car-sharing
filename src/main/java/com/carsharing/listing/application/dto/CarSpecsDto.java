package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;

public record CarSpecsDto(String plate, BodyType bodyType, FuelType fuelType, int seats, int doors) {
}
