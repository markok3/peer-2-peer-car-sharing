package com.carsharing.shared.domain;

import jakarta.persistence.Embeddable;
import java.util.Locale;
import java.util.regex.Pattern;

/** E-mail address, lower-cased. Shared by renters and hosts; never used as an identity (that is issuer + sub). */
@Embeddable
public record Email(String value) {

    private static final Pattern FORMAT = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public Email {
        value = Guard.notBlank(value, "email").toLowerCase(Locale.ROOT);
        Guard.isTrue(value.length() <= 254 && FORMAT.matcher(value).matches(), "email is not valid");
    }
}
