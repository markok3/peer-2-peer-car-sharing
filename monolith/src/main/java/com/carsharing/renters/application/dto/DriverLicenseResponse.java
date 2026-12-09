package com.carsharing.renters.application.dto;

import java.time.LocalDate;

public record DriverLicenseResponse(String number, LocalDate issuedOn, LocalDate expiresOn, boolean verified) {
}
