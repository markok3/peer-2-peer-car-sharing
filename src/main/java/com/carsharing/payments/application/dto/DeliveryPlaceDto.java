package com.carsharing.payments.application.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Delivery v1: where the host should bring the car. Either {@code airport} (IATA code), or {@code address} with the
 * renter's pin. Booking checks it and prices it; the page never sends the fee.
 */
public record DeliveryPlaceDto(
        @Pattern(regexp = "[A-Z]{3}") String airport,
        @Size(max = 300) String address,
        @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @DecimalMin("-180") @DecimalMax("180") Double longitude
) {
}
