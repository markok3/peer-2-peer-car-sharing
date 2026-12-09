package com.carsharing.booking.application.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Delivery v1: where the renter wants the car. Either {@code airport} (an IATA code the host hands over at), or
 * {@code address} with the pin the renter confirmed on the map.
 */
public record DeliveryRequestDto(
        @Pattern(regexp = "[A-Z]{3}") String airport,
        @Size(max = 300) String address,
        @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @DecimalMin("-180") @DecimalMax("180") Double longitude
) {
}
