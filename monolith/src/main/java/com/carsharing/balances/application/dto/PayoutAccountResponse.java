package com.carsharing.balances.application.dto;

import java.time.Instant;

/**
 * The host's payout account, as far as we know it. Bank and identity details stay with the provider.
 *
 * @param status          NOT_STARTED, ONBOARDING, READY or RESTRICTED
 * @param requirementsDue how many things the provider still needs from the host
 * @param readySince      when it could first receive money
 * @param provider        {@code fake} or {@code stripe}: which onboarding component the browser shows
 */
public record PayoutAccountResponse(String status, int requirementsDue, Instant readySince, String provider) {
}
