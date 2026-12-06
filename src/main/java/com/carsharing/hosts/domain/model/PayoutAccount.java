package com.carsharing.hosts.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.math.BigInteger;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Where the platform pays the host's earnings. The IBAN is stored without spaces, upper case, and must pass the
 * ISO 13616 check digits.
 */
@Embeddable
public record PayoutAccount(String iban, String accountHolder) {

    private static final Pattern FORMAT = Pattern.compile("^[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}$");

    public PayoutAccount {
        iban = Guard.notBlank(iban, "iban").replace(" ", "").toUpperCase(Locale.ROOT);
        accountHolder = Guard.notBlank(accountHolder, "accountHolder");
        Guard.isTrue(FORMAT.matcher(iban).matches() && hasValidCheckDigits(iban), "iban is not valid");
        Guard.isTrue(accountHolder.length() <= 200, "accountHolder must be at most 200 characters");
    }

    private static boolean hasValidCheckDigits(String iban) {
        String rearranged = iban.substring(4) + iban.substring(0, 4);
        StringBuilder digits = new StringBuilder();
        for (char c : rearranged.toCharArray()) {
            digits.append(Character.getNumericValue(c));
        }
        return new BigInteger(digits.toString()).mod(BigInteger.valueOf(97)).intValue() == 1;
    }
}
