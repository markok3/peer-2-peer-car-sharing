package com.carsharing.booking.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * The renter's latest request to return early and the host's answer, as both sides see it.
 *
 * @param status           {@code REQUESTED}, {@code ACCEPTED}, {@code DECLINED}, {@code WITHDRAWN}, {@code LAPSED},
 *                         {@code RETURNED} or {@code MISSED}
 * @param returnDate       the day the renter asked to return (the day the car is due once accepted)
 * @param bookedReturnDate the return day the renter booked
 * @param unusedDays       charged days the renter won't use: the full days after {@code returnDate} (which counts as
 *                         used) up to the booked return day
 * @param refundPerDay     what one booked day cost the renter (total ÷ booked days); the refund cap is this ×
 *                         {@code unusedDays}
 * @param refundAmount     accepted requests and what became of them: what the host gives back (0 for nothing), paid
 *                         once the status is {@code RETURNED}
 * @param maxRefundAmount  open requests only: the most the host may give back
 */
public record EarlyReturnResponse(
        String status,
        LocalDate returnDate,
        LocalDate bookedReturnDate,
        long unusedDays,
        BigDecimal refundPerDay,
        Instant requestedAt,
        String renterMessage,
        Instant answeredAt,
        String hostMessage,
        BigDecimal refundAmount,
        BigDecimal maxRefundAmount
) {
}
