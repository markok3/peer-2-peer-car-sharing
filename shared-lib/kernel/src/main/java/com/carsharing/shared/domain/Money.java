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

    /** The sum of two amounts in the same currency. */
    public Money plus(Money other) {
        Guard.isTrue(currency.equals(other.currency), "can't add %s to %s".formatted(other.currency, currency));
        return new Money(amount.add(other.amount), currency);
    }

    /** The difference of two amounts in the same currency; never negative. */
    public Money minus(Money other) {
        Guard.isTrue(currency.equals(other.currency),
                "can't subtract %s from %s".formatted(other.currency, currency));
        return new Money(amount.subtract(other.amount), currency);
    }

    public Money times(long factor) {
        return new Money(amount.multiply(BigDecimal.valueOf(factor)), currency);
    }
}
