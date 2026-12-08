package com.carsharing.claims.application.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * One item of a claim: what was damaged, the repair estimate, damage from the trip's check-out that shows it, and the
 * host's photos (Media images uploaded as {@code PUBLIC}).
 */
public record ClaimItemRequest(
        @NotBlank @Size(min = 10, max = 1000) String description,
        @NotNull @DecimalMin("0.01") @Digits(integer = 5, fraction = 2) BigDecimal estimate,
        @Size(max = 8) List<@NotNull UUID> damageIds,
        @Size(max = 10) List<@NotNull UUID> photoIds
) {
}
