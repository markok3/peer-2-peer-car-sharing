package com.carsharing.renters.application.dto;

import java.time.Instant;

/**
 * @param status    STARTED, IN_REVIEW, APPROVED or RETRY_NEEDED
 * @param retryHint why the renter should check again, else {@code null}
 */
public record LicenseCheckResponse(String status, String retryHint, Instant startedAt, Instant decidedAt) {
}
