package com.carsharing.claims.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A comment from the host or the renter, or a staff note. */
public record ClaimTextRequest(@NotBlank @Size(max = 2000) String text) {
}
