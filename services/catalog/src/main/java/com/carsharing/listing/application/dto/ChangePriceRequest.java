package com.carsharing.listing.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record ChangePriceRequest(@NotNull @Valid MoneyDto dailyPrice) {
}
