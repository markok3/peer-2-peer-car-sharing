package com.carsharing.balances.application.dto;

import java.math.BigDecimal;

/** An amount as the API sends it, for example {@code {"amount": 125.50, "currency": "EUR"}}. */
public record AmountResponse(BigDecimal amount, String currency) {
}
