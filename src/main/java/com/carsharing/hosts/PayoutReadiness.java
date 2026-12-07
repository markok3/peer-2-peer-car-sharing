package com.carsharing.hosts;

import java.util.UUID;

/**
 * Port of Hosts: whether a host can be paid (their payout account at the payment provider is ready). A host needs
 * it before activation (onboarding item {@code PAYOUT_ACCOUNT}).
 * <p>
 * Defined here and implemented by Balances, which owns payout accounts: Balances already depends on Hosts (it reads
 * {@link HostContacts}), so Hosts asking Balances directly would be a cycle. After a split this becomes a REST call
 * to the balances service.
 */
public interface PayoutReadiness {

    boolean isReady(UUID hostId);
}
