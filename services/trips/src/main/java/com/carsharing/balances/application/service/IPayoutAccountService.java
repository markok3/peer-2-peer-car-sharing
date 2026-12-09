package com.carsharing.balances.application.service;

import com.carsharing.balances.application.dto.OnboardingSessionResponse;
import com.carsharing.balances.application.dto.PayoutAccountResponse;
import com.carsharing.balances.domain.model.GatewayReference;
import com.carsharing.balances.domain.model.HostId;
import java.util.UUID;

/** Where hosts are paid: opening the account at the provider, its onboarding and what the provider says about it. */
public interface IPayoutAccountService {

    /** As we know it now (no provider call); NOT_STARTED when the host has none. */
    PayoutAccountResponse mine(UUID hostId);

    /** Opens the host's account at the provider, once; again returns the same account. */
    PayoutAccountResponse open(UUID hostId);

    /** A session for the provider's onboarding component (opens the account first if needed). */
    OnboardingSessionResponse startOnboarding(UUID hostId);

    /** Re-reads the host's account from the provider (after the onboarding component closes). */
    PayoutAccountResponse refresh(UUID hostId);

    /** Re-reads the account a provider event is about; unknown accounts are ignored. */
    void refreshFromProvider(GatewayReference account);

    /**
     * Re-reads the host's account from the provider just before a payout.
     *
     * @return whether money may be sent to it now
     */
    boolean confirmReady(HostId hostId);

    /** Whether the host's account can receive money (as last read from the provider). */
    boolean isReady(UUID hostId);
}
