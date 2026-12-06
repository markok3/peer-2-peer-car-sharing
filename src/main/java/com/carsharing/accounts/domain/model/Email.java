package com.carsharing.accounts.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jmolecules.ddd.types.ValueObject;

public record Email(String value) implements ValueObject {

    private static final Pattern FORMAT = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public Email {
        value = Guard.notBlank(value, "email").toLowerCase(Locale.ROOT);
        Guard.isTrue(value.length() <= 254 && FORMAT.matcher(value).matches(), "email is not valid");
    }
}
