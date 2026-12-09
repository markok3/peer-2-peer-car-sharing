package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.Optional;
import java.util.UUID;

/**
 * Value object: an account of the ledger (payments plan v3, section 4.1). Debit +, credit −.
 * <ul>
 *   <li>{@code PROVIDER_CLEARING}: trip money held at the payment provider for the platform.</li>
 *   <li>{@code PLATFORM_FEES}: what the platform earned (credit balance).</li>
 *   <li>{@code HOST_PENDING:<host>}: the host's share of trips not released yet (credit balance = owed).</li>
 *   <li>{@code HOST_AVAILABLE:<host>}: released, not sent yet; a debit balance is the host's debt.</li>
 *   <li>{@code HOST_DISPUTED:<host>}: money a renter's bank holds back from one of the host's trips until it decides
 *       (debit balance); the host's payouts stop while it is not zero.</li>
 *   <li>{@code PROVIDER_FEES}: what the payment provider charged the platform (debit balance = cost).</li>
 *   <li>{@code PLATFORM_LOSSES}: lost disputes, which the platform bears (debit balance = cost).</li>
 *   <li>{@code PROTECTION_FUND}: damage claims the platform paid hosts because the renter didn't (claims v3); a debit
 *       balance is what renters still owe the platform for them.</li>
 *   <li>{@code RENTER_DEPOSITS}: security deposits taken from renters' cards for a damage claim (security deposit v1),
 *       until they pay the claim or go back to the renter (credit balance = what we hold for renters).</li>
 * </ul>
 *
 * @param code as stored, for example {@code HOST_PENDING:9f49e8ca-...}
 */
public record LedgerAccount(String code) {

    private static final String HOST_PENDING = "HOST_PENDING:";
    private static final String HOST_AVAILABLE = "HOST_AVAILABLE:";
    private static final String HOST_DISPUTED = "HOST_DISPUTED:";

    public static final LedgerAccount PROVIDER_CLEARING = new LedgerAccount("PROVIDER_CLEARING");
    public static final LedgerAccount PLATFORM_FEES = new LedgerAccount("PLATFORM_FEES");
    public static final LedgerAccount PROVIDER_FEES = new LedgerAccount("PROVIDER_FEES");
    public static final LedgerAccount PLATFORM_LOSSES = new LedgerAccount("PLATFORM_LOSSES");
    public static final LedgerAccount PROTECTION_FUND = new LedgerAccount("PROTECTION_FUND");
    public static final LedgerAccount RENTER_DEPOSITS = new LedgerAccount("RENTER_DEPOSITS");

    public LedgerAccount {
        Guard.notBlank(code, "account");
        Guard.isTrue(code.matches(
                "PROVIDER_CLEARING|PLATFORM_FEES|PROVIDER_FEES|PLATFORM_LOSSES|PROTECTION_FUND|RENTER_DEPOSITS"
                        + "|HOST_(PENDING|AVAILABLE|DISPUTED):[0-9a-f-]{36}"),
                "unknown ledger account " + code);
    }

    public static LedgerAccount hostPending(HostId host) {
        return new LedgerAccount(HOST_PENDING + host.value());
    }

    public static LedgerAccount hostAvailable(HostId host) {
        return new LedgerAccount(HOST_AVAILABLE + host.value());
    }

    public static LedgerAccount hostDisputed(HostId host) {
        return new LedgerAccount(HOST_DISPUTED + host.value());
    }

    public boolean isHostPending() {
        return code.startsWith(HOST_PENDING);
    }

    public boolean isHostAvailable() {
        return code.startsWith(HOST_AVAILABLE);
    }

    public boolean isHostDisputed() {
        return code.startsWith(HOST_DISPUTED);
    }

    /** The host this account belongs to, if it is a host account. */
    public Optional<HostId> host() {
        if (isHostDisputed()) {
            return Optional.of(new HostId(UUID.fromString(code.substring(HOST_DISPUTED.length()))));
        }
        if (isHostPending()) {
            return Optional.of(new HostId(UUID.fromString(code.substring(HOST_PENDING.length()))));
        }
        if (isHostAvailable()) {
            return Optional.of(new HostId(UUID.fromString(code.substring(HOST_AVAILABLE.length()))));
        }
        return Optional.empty();
    }

    @Override
    public String toString() {
        return code;
    }
}
