package com.carsharing.claims.application.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Staff decide a claim under review: the amount the renter owes (0 denies it, the whole claim approves it), why
 * ({@code DecisionReason}), and the note both sides read.
 */
public record DecideClaimRequest(
        @NotNull @DecimalMin("0.00") @Digits(integer = 5, fraction = 2) BigDecimal approvedAmount,
        @NotBlank String reason,
        @NotBlank @Size(min = 10, max = 2000) String note
) {
}
