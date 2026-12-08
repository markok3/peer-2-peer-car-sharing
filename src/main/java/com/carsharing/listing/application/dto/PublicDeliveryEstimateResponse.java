package com.carsharing.listing.application.dto;

/**
 * The host's delivery to the searched point, as a search hit shows it: a guide, not a quote. Booking quotes the fee
 * for the exact address and trip at checkout (it also waives it from {@code freeFromDays}).
 *
 * @param distanceKm   whole kilometres from the car's spot to the searched point, as the fee counts them
 * @param fee          base fee plus the per-km fee for that distance
 * @param freeFromDays trips of at least this many days get delivery free; {@code null} when never
 */
public record PublicDeliveryEstimateResponse(int distanceKm, FeeDto fee, Integer freeFromDays) {
}
