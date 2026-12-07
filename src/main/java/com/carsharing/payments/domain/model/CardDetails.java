package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.YearMonth;
import java.util.Locale;
import java.util.Objects;

/**
 * What we may know about a card: brand, last four digits, expiry, the provider's fingerprint (the same card number
 * always has the same fingerprint, so a card is never saved twice) and the holder's name as typed. Never the number
 * or the security code: those stay with the payment provider (PCI DSS, SAQ A).
 *
 * @param brand       lower case, for example {@code visa}, {@code mastercard}, {@code amex}
 * @param fingerprint opaque, from the provider
 * @param holderName  may be {@code null}
 */
@Embeddable
public record CardDetails(
        String brand,
        @Column(name = "last4") String last4,
        int expMonth,
        int expYear,
        String fingerprint,
        String holderName
) {

    public CardDetails {
        brand = Guard.notBlank(brand, "brand").toLowerCase(Locale.ROOT);
        Guard.isTrue(brand.matches("[a-z_]{1,30}"), "brand is not a card brand");
        Guard.isTrue(Objects.nonNull(last4) && last4.matches("\\d{4}"), "last4 must be four digits");
        Guard.isTrue(expMonth >= 1 && expMonth <= 12, "expMonth must be 1 to 12");
        Guard.isTrue(expYear >= 2000 && expYear <= 2100, "expYear is not a year");
        fingerprint = Guard.notBlank(fingerprint, "fingerprint");
        Guard.isTrue(fingerprint.length() <= 100, "fingerprint is too long");
        holderName = Objects.isNull(holderName) || holderName.isBlank() ? null : holderName.strip();
        Guard.isTrue(Objects.isNull(holderName) || holderName.length() <= 100, "holderName is too long");
    }

    /** A card can pay until the end of its expiry month. */
    public boolean isExpiredIn(YearMonth month) {
        return YearMonth.of(expYear, expMonth).isBefore(month);
    }

    public boolean sameCardAs(CardDetails other) {
        return fingerprint.equals(other.fingerprint());
    }
}
