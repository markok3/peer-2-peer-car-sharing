package com.carsharing.booking.application.dto;

import java.math.BigDecimal;

/**
 * Delivery v1: whether and for how much the host delivers the car to a place for a trip
 * ({@code GET /api/v1/car-calendars/{listingId}/delivery-quote}). Never says where the car is.
 *
 * @param reason       why not, for the renter; {@code null} when deliverable
 * @param distanceKm   address only: whole kilometres from the car, rounded up; {@code null} for an airport or when
 *                     the host doesn't deliver to addresses
 * @param feeAmount    {@code null} when not deliverable
 * @param freeFromDays address delivery is free for trips of this many days or more, {@code null} for never
 */
public record DeliveryQuoteResponse(boolean deliverable, String reason, Integer distanceKm, BigDecimal feeAmount,
                                    String currency, Integer freeFromDays) {
}
