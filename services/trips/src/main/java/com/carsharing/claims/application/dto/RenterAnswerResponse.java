package com.carsharing.claims.application.dto;

import java.time.Instant;

/** @param answer {@code ACCEPTED} or {@code DISPUTED} */
public record RenterAnswerResponse(String answer, String comment, Instant answeredAt) {
}
