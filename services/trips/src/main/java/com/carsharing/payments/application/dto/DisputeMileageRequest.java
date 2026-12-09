package com.carsharing.payments.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The renter disputes a trip's extra kilometres, saying why (extra mileage v1). */
public record DisputeMileageRequest(@NotBlank @Size(min = 10, max = 1000) String reason) {
}
