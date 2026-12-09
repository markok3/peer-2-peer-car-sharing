package com.carsharing.balances.application.port;

import com.carsharing.balances.domain.model.GatewayReference;

/**
 * What the provider says about a payout account, read from the provider itself.
 *
 * @param transfersActive the provider accepts transfers to it now
 * @param requirementsDue how many things the provider still needs from the host
 */
public record PayoutAccountState(GatewayReference account, boolean transfersActive, int requirementsDue) {
}
