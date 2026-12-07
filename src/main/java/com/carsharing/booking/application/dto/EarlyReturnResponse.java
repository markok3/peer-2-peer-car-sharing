package com.carsharing.booking.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * The renter's latest request to return early and the host's answer, as both sides see it.
 *
 * @param status           {@code REQUESTED}, {@code ACCEPTED}, {@code DECLINED}, {@code WITHDRAWN} or {@code LAPSED}
 * @param returnDate       the day the renter asked to return (the trip's return day once accepted)
 * @param bookedReturnDate the return day the renter booked
 * @param daysGivenBack    days between the two
 * @param refundAmount     accepted requests only: what the host gave back (0 for nothing)
 * @param maxRefundAmount  open requests only: the most the host may give back (the price of the days returned)
 */
public record EarlyReturnResponse(
        String status,
        LocalDate returnDate,
        LocalDate bookedReturnDate,
        long daysGivenBack,
        Instant requestedAt,
        String renterMessage,
        Instant answeredAt,
        String hostMessage,
        BigDecimal refundAmount,
        BigDecimal maxRefundAmount
) {
}
