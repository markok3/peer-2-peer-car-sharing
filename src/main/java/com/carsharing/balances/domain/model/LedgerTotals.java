package com.carsharing.balances.domain.model;

/**
 * Value object: a host's balance in one currency as the ledger's postings add up (or as the running total says), in
 * the host's view: credit balances shown positive.
 *
 * @param pendingMinor   the host's share of trips not released yet
 * @param availableMinor released and not sent; negative = the host owes the platform
 * @param disputedMinor  held back by renters' banks for disputed trips
 * @param paidOutMinor   sent to the host, ever
 */
public record LedgerTotals(long pendingMinor, long availableMinor, long disputedMinor, long paidOutMinor) {
}
