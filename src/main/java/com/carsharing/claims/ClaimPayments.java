package com.carsharing.claims;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Claims' port (claims v2): how the renter's payment of each claim stands. Claims owns the interface and Payments
 * implements it, so Claims never depends on Payments (a query, one hop; Payments answers from its own data).
 */
public interface ClaimPayments {

    /** By claim id; a claim nothing is owed for yet is left out. */
    Map<UUID, ClaimPayment> paymentsOf(Collection<UUID> claimIds);
}
