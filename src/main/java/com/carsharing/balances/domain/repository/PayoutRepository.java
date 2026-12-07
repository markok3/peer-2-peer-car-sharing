package com.carsharing.balances.domain.repository;

import com.carsharing.balances.domain.model.HostEarningId;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.Payout;
import com.carsharing.balances.domain.model.PayoutId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Payouts are never deleted. Saving publishes the payout's events. */
public interface PayoutRepository extends Repository<Payout, PayoutId> {

    Payout save(Payout payout);

    Optional<Payout> findById(PayoutId id);

    /** At most one per earning (unique). */
    Optional<Payout> findByEarningId(HostEarningId earningId);

    /** What the host's payouts that are not sent yet (requested or refused) are about to send. */
    @Query("select coalesce(sum(p.amountMinor), 0) from Payout p where p.hostId = :host and p.status in ("
            + "com.carsharing.balances.domain.enums.PayoutStatus.REQUESTED, "
            + "com.carsharing.balances.domain.enums.PayoutStatus.FAILED)")
    long openAmountOf(HostId host);

    /** The host's latest payouts, newest first. */
    List<Payout> findTop100ByHostIdOrderByRequestedAtDesc(HostId hostId);
}
