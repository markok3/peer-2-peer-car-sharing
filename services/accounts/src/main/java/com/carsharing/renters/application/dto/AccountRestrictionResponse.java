package com.carsharing.renters.application.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Staff's suspension or termination of the account, as the renter and staff read it (support v6).
 *
 * @param kind        {@code SUSPENSION} or {@code TERMINATION}
 * @param reason      the reason code
 * @param statement   the statement of reasons
 * @param appealUntil the last moment the renter may appeal through support
 */
public record AccountRestrictionResponse(String kind, String reason, String statement, UUID decidedBy,
                                         Instant decidedAt, Instant appealUntil) {
}
