package com.carsharing.vehiclecatalog.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A vehicle identification number (ISO 3779): 17 letters and digits, never I, O or Q.
 * The first three characters are the world manufacturer identifier (WMI).
 */
public record Vin(String value) {

    private static final Pattern FORMAT = Pattern.compile("^[A-HJ-NPR-Z0-9]{17}$");

    public Vin {
        value = Guard.notBlank(value, "vin").replace(" ", "").toUpperCase(Locale.ROOT);
        Guard.isTrue(FORMAT.matcher(value).matches(), "vin must have 17 letters and digits, without I, O and Q");
    }

    public String wmi() {
        return value.substring(0, 3);
    }
}
