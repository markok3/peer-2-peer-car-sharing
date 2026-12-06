package com.carsharing.accounts.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record SubmitDriverLicenseRequest(
        @NotBlank @Size(max = 50) String number,
        @NotNull @PastOrPresent LocalDate issuedOn,
        @NotNull LocalDate expiresOn
) {
}
