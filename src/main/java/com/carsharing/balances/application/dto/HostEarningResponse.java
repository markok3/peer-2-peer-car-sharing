package com.carsharing.balances.application.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The host's share of one trip.
 *
 * @param gross     what the renter paid
 * @param fee       the platform fee ({@code feePercent} of gross)
 * @param refunded  what went back to the renter
 * @param net       what the host earns: gross − fee − the host's part of refunds
 * @param status    PENDING_TRIP, IN_DISPUTE_WINDOW, AVAILABLE, PAID_OUT or REVERSED
 * @param releaseOn    when it becomes available (set once the trip ended or was cancelled)
 * @param underDispute the renter's bank is disputing the trip's payment right now
 * @param kind         {@code TRIP}, or {@code CLAIM}: a renter paid for a damage claim (claims v2, no fee)
 * @param claimId      the damage claim of a {@code CLAIM} earning
 */
public record HostEarningResponse(UUID id, UUID bookingId, UUID listingId, String carName, LocalDate tripStart,
                                  LocalDate tripEnd, AmountResponse gross, AmountResponse fee,
                                  double feePercent, AmountResponse refunded, AmountResponse net, String status,
                                  Instant chargedAt, Instant releaseOn, Instant releasedAt,
                                  boolean underDispute, String kind, UUID claimId) {
}
