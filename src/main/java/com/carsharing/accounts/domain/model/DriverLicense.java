package com.carsharing.accounts.domain.model;

import com.carsharing.shared.domain.Guard;
import java.time.LocalDate;
import org.jmolecules.ddd.types.ValueObject;

/**
 * A renter's driver's license. Only a verified, unexpired license lets a renter book.
 */
public record DriverLicense(String number, LocalDate issuedOn, LocalDate expiresOn, boolean verified)
        implements ValueObject {

    public DriverLicense {
        number = Guard.notBlank(number, "license number");
        Guard.notNull(issuedOn, "license issuedOn");
        Guard.notNull(expiresOn, "license expiresOn");
        Guard.isTrue(expiresOn.isAfter(issuedOn), "license must expire after it was issued");
    }

    public static DriverLicense submitted(String number, LocalDate issuedOn, LocalDate expiresOn) {
        return new DriverLicense(number, issuedOn, expiresOn, false);
    }

    public DriverLicense markVerified() {
        return new DriverLicense(number, issuedOn, expiresOn, true);
    }

    public boolean isExpiredOn(LocalDate date) {
        return !expiresOn.isAfter(date);
    }

    public boolean isValidOn(LocalDate date) {
        return verified && !isExpiredOn(date);
    }
}
