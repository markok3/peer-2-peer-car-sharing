package com.carsharing.balances.application.dto;

import java.util.UUID;

/** Whether the host's payout account at the provider is ready to receive transfers (Hosts' {@code PayoutReadiness}). */
public record PayoutReadinessResponse(UUID hostId, boolean ready) {
}
