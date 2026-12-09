package com.carsharing.reviews.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The host's public reply under the renter's review. */
public record ReplyRequest(@NotBlank @Size(max = 1000) String text) {
}
