package com.carsharing.reviews.application.dto;

/**
 * The average stars of one category, rounded to one decimal. {@code category} for cars: {@code cleanliness},
 * {@code maintenance}, {@code communication}, {@code convenience}, {@code accuracy}; for renters:
 * {@code communication}, {@code cleanliness}, {@code rulesFollowed}.
 */
public record CategoryAverageResponse(String category, double average) {
}
