package com.carsharing.hosts.infrastructure.balances;

import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Balances' answer to Hosts' port {@code PayoutReadiness} over HTTP (migration step 10, D3): Balances'
 * {@code GET /internal/v1/payout-readiness/{hostId}}, in the monolith (Trips) since step 8 was skipped.
 */
@HttpExchange("/internal/v1/payout-readiness")
public interface PayoutReadinessClient {

    @GetExchange("/{hostId}")
    Readiness readiness(@PathVariable UUID hostId);

    record Readiness(UUID hostId, boolean ready) {
    }
}
