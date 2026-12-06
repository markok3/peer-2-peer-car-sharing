package com.carsharing.hosts.application.dto;

import java.time.LocalDate;

/** The host's driver's license without its full number. */
public record HostDriverLicenseResponse(
        String country,
        String numberLastDigits,
        String firstName,
        String lastName,
        LocalDate dateOfBirth,
        LocalDate expiresOn
) {
}
