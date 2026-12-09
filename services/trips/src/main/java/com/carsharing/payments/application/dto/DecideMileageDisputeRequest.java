package com.carsharing.payments.application.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Our team decides a renter's dispute of a trip's extra kilometres (extra mileage v1).
 *
 * @param owedAmount what the renter owes, from 0 to the whole charge, in the charge's currency; what was paid above it
 *                   goes back to their card
 * @param note       read by the renter and the host
 * @param caseId     the support case the decision was made for, if any (recorded in the staff audit log)
 */
public record DecideMileageDisputeRequest(
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal owedAmount,
        @NotBlank @Size(min = 10, max = 2000) String note,
        UUID caseId
) {
}
