package com.carsharing.hosts.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** @param country ISO 3166-1 alpha-2 code of the issuing country, for example {@code MK} */
public record SubmitDriverLicenseRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z]{2}$") String country,
        @NotBlank @Size(max = 30) String number,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotNull LocalDate dateOfBirth,
        @NotNull LocalDate expiresOn
) {
}
