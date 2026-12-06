package com.carsharing.shared.domain;

import jakarta.persistence.Embeddable;
import java.util.regex.Pattern;

/**
 * A mobile number in E.164 format ({@code +}, country code and number, at most 15 digits), the format SMS and
 * verification providers expect. Spaces are removed.
 */
@Embeddable
public record PhoneNumber(String value) {

    private static final Pattern E164 = Pattern.compile("^\\+[1-9]\\d{6,14}$");

    public PhoneNumber {
        value = Guard.notBlank(value, "phoneNumber").replace(" ", "");
        Guard.isTrue(E164.matcher(value).matches(),
                "phoneNumber must be in international format, for example +38970123456");
    }
}
