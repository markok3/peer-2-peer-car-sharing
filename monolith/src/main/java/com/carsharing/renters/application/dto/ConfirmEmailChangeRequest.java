package com.carsharing.renters.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param token the token from the confirmation link */
public record ConfirmEmailChangeRequest(@NotBlank @Size(max = 200) String token) {
}
