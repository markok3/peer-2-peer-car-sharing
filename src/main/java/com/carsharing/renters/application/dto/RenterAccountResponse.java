package com.carsharing.renters.application.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * @param pendingEmail          a new email waiting for confirmation, {@code null} when none is
 * @param pendingEmailExpiresAt when its confirmation link stops working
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
        Instant pendingEmailExpiresAt
) {
}
