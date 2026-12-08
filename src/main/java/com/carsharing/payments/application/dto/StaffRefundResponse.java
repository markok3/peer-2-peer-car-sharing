package com.carsharing.payments.application.dto;

import java.time.Instant;
import java.util.UUID;

/** One refund of a trip payment as staff see it (support v6). Goodwill refunds also say who, why and for which case. */
public record StaffRefundResponse(UUID id, AmountResponse amount, String reason, String status, Instant requestedAt,
                                  Instant completedAt, String failureReason, UUID requestedBy, String note,
                                  UUID caseId) {
}
