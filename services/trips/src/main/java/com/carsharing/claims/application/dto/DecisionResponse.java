package com.carsharing.claims.application.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Our team's decision.
 *
 * @param outcome       {@code APPROVED}, {@code PARTLY_APPROVED} or {@code DENIED}
 * @param reason        a {@code DecisionReason} name
 * @param decidedByName the staff member, shown to staff only ({@code null} for the host and the renter)
 */
public record DecisionResponse(String outcome, BigDecimal approvedAmount, String reason, String note,
                               String decidedByName, Instant decidedAt) {
}
