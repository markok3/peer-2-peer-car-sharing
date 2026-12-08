package com.carsharing.payments.application.dto;

import java.time.Instant;
import java.util.UUID;

/** A renter's bank disputing a trip's charge, as staff see it (support v6). */
public record StaffDisputeResponse(UUID id, AmountResponse amount, String reason, String status, Instant openedAt,
                                   Instant respondBy, Instant closedAt) {
}
