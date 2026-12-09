package com.carsharing.payments.application.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** The renter pays a trip's extra kilometres with one of their saved cards (extra mileage v1). */
public record PayMileageRequest(@NotNull UUID paymentMethodId) {
}
