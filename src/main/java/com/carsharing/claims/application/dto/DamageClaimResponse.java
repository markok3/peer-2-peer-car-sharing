package com.carsharing.claims.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * A damage claim as the caller may see it: staff notes and staff names only for staff.
 *
 * @param viewer     {@code HOST}, {@code RENTER} or {@code STAFF}
 * @param owedAmount what the renter owes: the claim once accepted, the approved amount once decided; else {@code null}
 * @param payment    how paying it stands (claims v2); {@code null} until Payments opened it
 */
public record DamageClaimResponse(UUID id, UUID bookingId, UUID listingId, String carName, UUID hostId,
                                  String hostName, UUID renterId, String renterName, LocalDate tripStartDate,
                                  LocalDate tripEndDate, String status, BigDecimal claimedAmount, String currency,
                                  Instant filedAt, Instant answerDueAt, RenterAnswerResponse answer,
                                  Instant inReviewSince, DecisionResponse decision, Instant withdrawnAt,
                                  BigDecimal owedAmount, List<ClaimItemResponse> items,
                                  List<ClaimEntryResponse> entries, String viewer, boolean canAnswer,
                                  boolean canComment, boolean canWithdraw, boolean canDecide,
                                  ClaimPaymentResponse payment) {
}
