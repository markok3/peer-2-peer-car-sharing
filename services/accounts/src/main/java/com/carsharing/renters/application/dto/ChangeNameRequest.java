package com.carsharing.renters.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangeNameRequest(
        @NotBlank(message = "Enter your first name") @Size(max = 100) String firstName,
        @NotBlank(message = "Enter your last name") @Size(max = 100) String lastName
) {
}
