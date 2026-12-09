package com.carsharing.renters.application.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param newEmail        the address to switch to; it gets a confirmation link
 * @param currentPassword proves the renter is at the keyboard
 */
public record RequestEmailChangeRequest(
        @NotBlank(message = "Enter your new email") @Email(message = "Enter a valid email")
        @Size(max = 254) String newEmail,
        @NotBlank(message = "Enter your current password") @Size(max = 128) String currentPassword
) {
}
