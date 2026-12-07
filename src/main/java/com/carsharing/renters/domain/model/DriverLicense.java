package com.carsharing.renters.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.Objects;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/**
 * A renter's driver's license, as the ID verification provider read it. Only a verified, unexpired license lets a
 * renter book. Renters never type their license; nobody at the company checks it by hand.
 */
@Embeddable
public record DriverLicense(String number, LocalDate issuedOn, LocalDate expiresOn, boolean verified) {

    public DriverLicense {
        number = Guard.notBlank(number, "license number");
        Guard.notNull(expiresOn, "license expiresOn");
        Guard.isTrue(Objects.isNull(issuedOn) || expiresOn.isAfter(issuedOn), "license must expire after it was issued");
    }

    /**
     * A license the ID verification provider approved. Verified licenses are the only ones a renter account holds.
     *
     * @param issuedOn {@code null} when the provider does not read it
     */
    public static DriverLicense verifiedByProvider(String number, LocalDate issuedOn, LocalDate expiresOn) {
        return new DriverLicense(number, issuedOn, expiresOn, true);
    }

    public boolean isExpiredOn(LocalDate date) {
        return !expiresOn.isAfter(date);
    }

    public boolean isValidOn(LocalDate date) {
        return verified && !isExpiredOn(date);
    }
}
