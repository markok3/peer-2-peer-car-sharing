package com.carsharing.balances.application.port;

import com.carsharing.balances.domain.model.GatewayReference;

/**
 * A verified provider event about a payout account. Only the ids are taken from it: the account itself is re-read
 * from the provider.
 *
 * @param account {@code null} when the event is not about a payout account (ignored)
 */
public record AccountEvent(String eventId, String type, GatewayReference account) {
}
