package com.carsharing.payments.application.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One trip's payment in the renter's history.
 *
 * @param endDate   the return day
 * @param refunded  how much was paid back (refunds come in slice 3)
 * @param status    {@code AUTHORIZED}, {@code CAPTURED}, {@code VOIDED} or {@code FAILED}
 * @param createdAt when the renter paid
 */
public record TripPaymentResponse(UUID id, UUID bookingId, String carName, LocalDate startDate, LocalDate endDate,
                                  AmountResponse amount, AmountResponse refunded, String status, CardLabel card,
                                  Instant createdAt) {

    /** The card that paid, as brand and last 4 only. */
    public record CardLabel(String brand, String last4) {
    }
}
