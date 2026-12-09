package com.carsharing.payments.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The browser confirmed the card setup with the bank; the backend now reads it back from the provider. */
public record CompleteCardSetupRequest(
        @NotBlank @Size(max = 255) @Pattern(regexp = "[A-Za-z0-9_\\-]+") String setupId
) {
}
