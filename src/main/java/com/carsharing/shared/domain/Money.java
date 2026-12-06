package com.carsharing.shared.domain;

import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;

/**
 * An amount of money in a currency. Never negative.
 */
@Embeddable
public record Money(BigDecimal amount, String currency) {

    public Money {
        Guard.notNull(amount, "amount");
        Guard.notBlank(currency, "currency");
        Guard.isTrue(amount.signum() >= 0, "amount must not be negative");
        currency = Currency.getInstance(currency.strip().toUpperCase()).getCurrencyCode();
        amount = amount.setScale(2, RoundingMode.HALF_UP);
    }

    public static Money of(BigDecimal amount, String currency) {
        return new Money(amount, currency);
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public Money times(long factor) {
        return new Money(amount.multiply(BigDecimal.valueOf(factor)), currency);
    }
}
