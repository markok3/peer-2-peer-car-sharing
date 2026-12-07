package com.carsharing.support.application.dto;

import java.time.Instant;

public record SatisfactionResponse(int rating, String comment, Instant ratedAt) {
}
