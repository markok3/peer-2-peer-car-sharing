package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Locale;

/**
 * Payments' own money value (plan v3, section 2): whole minor units (cents) and an ISO 4217 currency, so amounts sent
 * to the provider are never rounded. Never negative. Not shared with other modules.
 *
 * @param minor    amount in the currency's smallest unit, for example 12550 for EUR 125.50
 * @param currency ISO 4217 code, upper case
 */
@Embeddable
public record Amount(@Column(name = "amount_minor") long minor, @Column(name = "currency") String currency) {

    public Amount {
        Guard.isTrue(minor >= 0, "amount must not be negative");
        currency = Currency.getInstance(Guard.notBlank(currency, "currency").strip().toUpperCase(Locale.ROOT))
                .getCurrencyCode();
    }

    /**
     * From a decimal amount (for example Booking's price). More decimals than the currency has is an error, never
     * rounded away.
     */
    public static Amount of(BigDecimal major, String currency) {
        Guard.notNull(major, "amount");
        Currency unit = Currency.getInstance(Guard.notBlank(currency, "currency").strip().toUpperCase(Locale.ROOT));
        BigDecimal minor = major.setScale(Math.max(unit.getDefaultFractionDigits(), 0), RoundingMode.UNNECESSARY)
                .movePointRight(Math.max(unit.getDefaultFractionDigits(), 0));
        return new Amount(minor.longValueExact(), unit.getCurrencyCode());
    }

    /** As a decimal amount, for example 125.50. */
    public BigDecimal major() {
        return BigDecimal.valueOf(minor, Math.max(Currency.getInstance(currency).getDefaultFractionDigits(), 0));
    }

    public boolean isPositive() {
        return minor > 0;
    }

    public boolean sameCurrencyAs(Amount other) {
        return currency.equals(other.currency());
    }

    @Override
    public String toString() {
        return major().toPlainString() + " " + currency;
    }
}
