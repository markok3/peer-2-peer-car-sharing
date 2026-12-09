package com.carsharing.renters.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * The realm's password policy (at least 10 and at most 128 characters, not the email) is checked again by Keycloak.
 */
public record ChangePasswordRequest(
        @NotBlank(message = "Enter your current password") @Size(max = 128) String currentPassword,
        @NotBlank(message = "Enter a new password")
        @Size(min = 10, max = 128, message = "Use 10 to 128 characters") String newPassword
) {
}
