package com.carsharing.payments.application.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Our support team gives money back as a gesture (support v6), in the trip's currency.
 *
 * @param amount in major units, for example 25.00
 * @param note   why, for the trip's record (not sent to the renter)
 * @param caseId the support case it belongs to, if any
 */
public record GoodwillRefundRequest(@NotNull @DecimalMin("0.01") @Digits(integer = 7, fraction = 2) BigDecimal amount,
                                    @NotBlank @Size(max = 500) String note, UUID caseId) {
}
