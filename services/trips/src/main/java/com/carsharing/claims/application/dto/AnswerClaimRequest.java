package com.carsharing.claims.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The renter accepts a claim, or disputes it (then {@code comment} says why, at least 10 characters). */
public record AnswerClaimRequest(@NotNull Boolean accept, @Size(max = 2000) String comment) {
}
