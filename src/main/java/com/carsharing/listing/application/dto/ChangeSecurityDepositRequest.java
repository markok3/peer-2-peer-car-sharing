package com.carsharing.listing.application.dto;

import jakarta.validation.Valid;

/**
 * Security deposit v1: what renters leave on their card for this car.
 *
 * @param amount {@code null} for no deposit; otherwise a whole amount in the car's currency
 */
public record ChangeSecurityDepositRequest(@Valid MoneyDto amount) {
}
