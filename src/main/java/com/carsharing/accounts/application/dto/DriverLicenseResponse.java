package com.carsharing.accounts.application.dto;

import java.time.LocalDate;

public record DriverLicenseResponse(String number, LocalDate issuedOn, LocalDate expiresOn, boolean verified) {
}
