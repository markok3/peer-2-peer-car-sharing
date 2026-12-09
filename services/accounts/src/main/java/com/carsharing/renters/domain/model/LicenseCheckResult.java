package com.carsharing.renters.domain.model;

import com.carsharing.renters.domain.enums.LicenseCheckOutcome;
import com.carsharing.shared.domain.Guard;
import java.time.LocalDate;

/**
 * The provider's decision about one check, as Renters understands it. The document fields are filled only when the
 * provider approved a document.
 *
 * @param renterId       whose check it is (sent to the provider when the check started)
 * @param driverLicense  {@code true} when the approved document is a driver's license (not an ID card or passport)
 * @param issuedOn       may be {@code null} when the provider does not read it
 * @param reason         the provider's reason when the renter must check again, else {@code null}
 */
public record LicenseCheckResult(
        RenterId renterId,
        String checkId,
        LicenseCheckOutcome outcome,
        boolean driverLicense,
        String number,
        LocalDate issuedOn,
        LocalDate expiresOn,
        String reason
) {

    public LicenseCheckResult {
        Guard.notNull(renterId, "renterId");
        checkId = Guard.notBlank(checkId, "checkId");
        Guard.notNull(outcome, "outcome");
    }
}
