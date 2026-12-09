package com.carsharing.balances.domain.repository;

import com.carsharing.balances.domain.model.GatewayReference;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.PayoutAccount;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Payout accounts are never deleted. Saving publishes the account's events. */
public interface PayoutAccountRepository extends Repository<PayoutAccount, HostId> {

    PayoutAccount save(PayoutAccount account);

    Optional<PayoutAccount> findById(HostId hostId);

    /** The account the provider's event is about. */
    Optional<PayoutAccount> findByReference(GatewayReference reference);
}
