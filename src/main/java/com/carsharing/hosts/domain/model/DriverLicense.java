package com.carsharing.hosts.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import java.time.Period;
import java.util.Locale;
import java.util.Set;

/**
 * The host's driver's license, as the host entered it. Hosts' own value object; Renters has its own.
 *
 * @param country ISO 3166-1 alpha-2 code of the issuing country
 */
@Embeddable
public record DriverLicense(
        String country,
        String number,
        String firstName,
        String lastName,
        LocalDate dateOfBirth,
        LocalDate expiresOn
) {

    private static final Set<String> COUNTRIES = Set.of(Locale.getISOCountries());

    public DriverLicense {
        country = Guard.notBlank(country, "license country").toUpperCase(Locale.ROOT);
        Guard.isTrue(COUNTRIES.contains(country), "license country must be an ISO country code");
        number = Guard.notBlank(number, "license number").toUpperCase(Locale.ROOT);
        Guard.isTrue(number.length() <= 30, "license number must be at most 30 characters");
        firstName = Guard.notBlank(firstName, "license firstName");
        lastName = Guard.notBlank(lastName, "license lastName");
        Guard.notNull(dateOfBirth, "license dateOfBirth");
        Guard.notNull(expiresOn, "license expiresOn");
        Guard.isTrue(expiresOn.isAfter(dateOfBirth), "license must expire after the date of birth");
    }

    public boolean isExpiredOn(LocalDate date) {
        return !expiresOn.isAfter(date);
    }

    public int holderAgeOn(LocalDate date) {
        return Period.between(dateOfBirth, date).getYears();
    }

    /** The last four characters, for showing the license back without exposing its number. */
    public String lastDigits() {
        return number.substring(Math.max(0, number.length() - 4));
    }
}
