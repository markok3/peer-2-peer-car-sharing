package com.carsharing.reviews.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Staff take a review down. {@code reason}: {@code IRRELEVANT}, {@code PERSONAL_INFORMATION}, {@code OFFENSIVE},
 * {@code DISCRIMINATION}, {@code EXTORTION} or {@code OTHER_POLICY_BREACH}.
 */
public record RemoveReviewRequest(@NotBlank String reason, @Size(max = 500) String note) {
}
