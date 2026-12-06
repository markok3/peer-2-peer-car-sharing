package com.carsharing.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import org.jmolecules.ddd.types.ValueObject;

/**
 * An amount of money in a currency. Never negative.
 */
public record Money(BigDecimal amount, String currency) implements ValueObject {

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
