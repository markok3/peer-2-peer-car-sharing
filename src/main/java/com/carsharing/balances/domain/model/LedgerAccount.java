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
 * </ul>
 *
 * @param code as stored, for example {@code HOST_PENDING:9f49e8ca-...}
 */
public record LedgerAccount(String code) {

    private static final String HOST_PENDING = "HOST_PENDING:";
    private static final String HOST_AVAILABLE = "HOST_AVAILABLE:";

    public static final LedgerAccount PROVIDER_CLEARING = new LedgerAccount("PROVIDER_CLEARING");
    public static final LedgerAccount PLATFORM_FEES = new LedgerAccount("PLATFORM_FEES");

    public LedgerAccount {
        Guard.notBlank(code, "account");
        Guard.isTrue(code.matches("PROVIDER_CLEARING|PLATFORM_FEES|HOST_(PENDING|AVAILABLE):[0-9a-f-]{36}"),
                "unknown ledger account " + code);
    }

    public static LedgerAccount hostPending(HostId host) {
        return new LedgerAccount(HOST_PENDING + host.value());
    }

    public static LedgerAccount hostAvailable(HostId host) {
        return new LedgerAccount(HOST_AVAILABLE + host.value());
    }

    public boolean isHostPending() {
        return code.startsWith(HOST_PENDING);
    }

    public boolean isHostAvailable() {
        return code.startsWith(HOST_AVAILABLE);
    }

    /** The host this account belongs to, if it is a host account. */
    public Optional<HostId> host() {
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
