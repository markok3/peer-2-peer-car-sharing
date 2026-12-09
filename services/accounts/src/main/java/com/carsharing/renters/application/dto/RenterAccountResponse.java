package com.carsharing.renters.application.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * @param pendingEmail          a new email waiting for confirmation, {@code null} when none is
 * @param pendingEmailExpiresAt when its confirmation link stops working
 * @param restriction           staff's suspension or termination with its statement of reasons, {@code null} when
 *                              the account is not restricted (support v6)
 */
public record RenterAccountResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        DriverLicenseResponse driverLicense,
        LicenseCheckResponse licenseCheck,
        String status,
        EmailPreferencesResponse emailPreferences,
        String pendingEmail,
        Instant pendingEmailExpiresAt,
        AccountRestrictionResponse restriction
) {
}
