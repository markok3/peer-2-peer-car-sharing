package com.carsharing.renters.application.dto;

import java.util.UUID;

public record RenterAccountResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        DriverLicenseResponse driverLicense,
        LicenseCheckResponse licenseCheck,
        String status,
        EmailPreferencesResponse emailPreferences
) {
}
