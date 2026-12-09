package com.carsharing.listing.application.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

/** An amount that may be zero (a free delivery), unlike {@link MoneyDto}. */
public record FeeDto(
        @NotNull @DecimalMin("0.00") @Digits(integer = 6, fraction = 2) BigDecimal amount,
        @NotNull @Pattern(regexp = "[A-Z]{3}") String currency
) {
}
