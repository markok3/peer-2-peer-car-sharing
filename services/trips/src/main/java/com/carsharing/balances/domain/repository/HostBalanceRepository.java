package com.carsharing.balances.domain.repository;

import com.carsharing.balances.domain.model.HostBalance;
import com.carsharing.balances.domain.model.HostBalanceId;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Host balances are never deleted. */
public interface HostBalanceRepository extends Repository<HostBalance, HostBalanceId> {

    HostBalance save(HostBalance balance);

    Optional<HostBalance> findById(HostBalanceId id);

    /** Every host balance (the reconciliation checks each against the ledger). */
    @Query("select b.id from HostBalance b")
    List<HostBalanceId> findAllIds();

    /**
     * Loads the balance and locks its row until the transaction ends ({@code SELECT ... FOR UPDATE}), so entries for
     * the same host from different events are applied one after the other instead of failing on the version.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<HostBalance> findForUpdateById(HostBalanceId id);
}
