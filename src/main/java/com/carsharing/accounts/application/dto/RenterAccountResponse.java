package com.carsharing.accounts.application.dto;

import java.util.UUID;

public record RenterAccountResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        DriverLicenseResponse driverLicense,
        String status
) {
}
